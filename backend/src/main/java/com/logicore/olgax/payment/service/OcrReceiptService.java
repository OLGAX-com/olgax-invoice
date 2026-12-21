package com.logicore.olgax.payment.service;

import com.logicore.olgax.common.security.BranchScope;
import org.springframework.jdbc.core.JdbcTemplate;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.payment.dto.OcrExtractionResponse;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import net.sourceforge.tess4j.Tesseract;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Provides the ocr receipt service service for the Payment module.
 *
 * @author Olgax development team
 */
@Service
public class OcrReceiptService {

    private static final Logger LOGGER = LoggerFactory.getLogger(OcrReceiptService.class);
    private static final long MAX_IMAGE_PIXELS = 20_000_000L;
    private static final Pattern TOTAL_AMOUNT = Pattern.compile(
            "(?i)(?:\\bgrand\\s+total\\b|\\bamount\\s+due\\b|\\btotal\\b)[^\\r\\n]{0,40}?([0-9](?:[0-9.,]*[0-9])?)");
    private static final Pattern ANY_AMOUNT = Pattern.compile(
            "(?<![\\w/])(?:[$€£₹]\\s*)?([0-9](?:[0-9.,]*[0-9])?)(?![\\w/])");
    private static final Pattern DATE_VALUE = Pattern.compile(
            "\\b(?:\\d{4}-\\d{1,2}-\\d{1,2}|\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4})\\b");
    private static final Pattern EMBEDDED_TEXT = Pattern.compile("[A-Za-z][A-Za-z0-9 $.,:/#&()-]{3,}");
    private static final List<String> CATEGORIES = List.of(
            "Travel", "Utilities", "Software", "Office Supplies", "Meals", "General");

    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final JdbcTemplate jdbc;
    private final Path receiptRoot;
    private final String tessdataPath;

/**
 * Executes the ocr receipt service operation for this service.
 */
    public OcrReceiptService(
            UserRepository userRepository,
            ExpenseRepository expenseRepository,
            JdbcTemplate jdbc,
            @Value("${app.uploads.receipts-directory:uploads/receipts}") String receiptsDirectory,
            @Value("${app.ocr.tessdata-path:}") String tessdataPath) {
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.jdbc = jdbc;
        this.receiptRoot = Path.of(receiptsDirectory).toAbsolutePath().normalize();
        this.tessdataPath = tessdataPath;
    }

/**
 * Executes the extract operation for this service.
 * @param email input supplied for the operation
 * @param upload input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public OcrExtractionResponse extract(String email, MultipartFile upload) {
        User actor = getActor(email);
        if (upload == null || upload.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a receipt image");
        }
        if (upload.getSize() > 20L * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Receipt images must be 20 MB or smaller");
        }

        byte[] imageBytes;
        String extension;
        try {
            imageBytes = upload.getBytes();
            extension = validateImage(imageBytes);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt image could not be read", exception);
        }

        Long organizationId = actor.getOrganization().getId();
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        if (BranchScope.current() != null) {
            jdbc.update("INSERT INTO receipt_uploads (organization_id, branch_id, user_id, filename) VALUES (?, ?, ?, ?)",
                    organizationId, BranchScope.branchForInsert(), actor.getId(), filename);
        }
        Path organizationDirectory = receiptRoot.resolve(organizationId.toString()).normalize();
        Path target = organizationDirectory.resolve(filename).normalize();
        if (!organizationDirectory.startsWith(receiptRoot) || !target.startsWith(organizationDirectory)) {
            throw new IllegalStateException("Receipt storage path escaped its organization directory");
        }

        try {
            Files.createDirectories(receiptRoot);
            Files.createDirectories(organizationDirectory);
            Files.write(target, imageBytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to store receipt image", exception);
        }

        OcrResult ocrResult = runOcr(target, imageBytes, upload.getOriginalFilename());
        ParsedReceipt parsed = parseText(ocrResult.text());
        BigDecimal confidence = confidence(ocrResult.text(), parsed);
        if (!ocrResult.nativeOcrAvailable()) {
            confidence = confidence.min(new BigDecimal("0.3000"));
        }
        boolean manualCheck = confidence.compareTo(new BigDecimal("0.7500")) < 0
                || parsed.vendor() == null || parsed.amount() == null || parsed.expenseDate() == null;
        String receiptUrl = "/api/expenses/receipts/" + organizationId + "/" + filename;
        return new OcrExtractionResponse(
                parsed.vendor(),
                parsed.amount(),
                parsed.expenseDate(),
                parsed.category(),
                confidence,
                manualCheck,
                receiptUrl,
                ocrResult.text());
    }

/**
 * Executes the read receipt operation for this service.
 * @param email input supplied for the operation
 * @param organizationId input supplied for the operation
 * @param filename input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public ReceiptFile readReceipt(String email, Long organizationId, String filename) {
        User actor = getActor(email);
        if (!actor.getOrganization().getId().equals(organizationId) || !isValidFilename(filename)) {
            throw new ResourceNotFoundException("Receipt", "filename", filename);
        }
        if (BranchScope.current() != null
                && !expenseRepository.existsByOrganizationIdAndReceiptImageUrl(
                        organizationId, receiptUrl(organizationId, filename))
                && !ownsPendingUpload(actor, organizationId, filename, BranchScope.current().writeBranchId())) {
            throw new ResourceNotFoundException("Receipt", "filename", filename);
        }
        Path directory = receiptRoot.resolve(organizationId.toString()).normalize();
        Path receipt = directory.resolve(filename).normalize();
        if (!directory.startsWith(receiptRoot) || !receipt.startsWith(directory) || !Files.isRegularFile(receipt)) {
            throw new ResourceNotFoundException("Receipt", "filename", filename);
        }
        try {
            String contentType = filename.endsWith(".png") ? "image/png" : "image/jpeg";
            return new ReceiptFile(Files.readAllBytes(receipt), contentType);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read stored receipt image", exception);
        }
    }

/**
 * Executes the delete receipt if unreferenced operation for this service.
 * @param email input supplied for the operation
 * @param receiptImageUrl input supplied for the operation
 */
    @Transactional
    public void deleteReceiptIfUnreferenced(String email, String receiptImageUrl) {
        User actor = getActor(email);
        ReceiptPath receiptPath = parseReceiptUrl(receiptImageUrl);
        if (receiptPath == null || !receiptPath.organizationId().equals(actor.getOrganization().getId())) {
            return;
        }
        boolean referenced = expenseRepository.countReceiptReferencesAcrossBranches(
                actor.getOrganization().getId(), receiptImageUrl) > 0;
        if (referenced) return;

        Path directory = receiptRoot.resolve(receiptPath.organizationId().toString()).normalize();
        Path file = directory.resolve(receiptPath.filename()).normalize();
        if (!directory.startsWith(receiptRoot) || !file.startsWith(directory)) {
            throw new IllegalStateException("Receipt deletion path escaped its organization directory");
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to delete stored receipt image", exception);
        }
    }

/**
 * Executes the validate receipt url operation for this service.
 * @param actor input supplied for the operation
 * @param branchId input supplied for the operation
 * @param receiptImageUrl input supplied for the operation
 */
    public void validateReceiptUrl(User actor, Long branchId, String receiptImageUrl) {
        Long organizationId = actor.getOrganization().getId();
        if (receiptImageUrl == null || receiptImageUrl.isBlank()) return;
        ReceiptPath receiptPath = parseReceiptUrl(receiptImageUrl);
        if (receiptPath == null || !receiptPath.organizationId().equals(organizationId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt URL must belong to this organization");
        }
        if (BranchScope.current() != null
                && !expenseRepository.existsByOrganizationIdAndBranchIdAndReceiptImageUrl(
                        organizationId, branchId, receiptImageUrl)
                && !ownsPendingUpload(actor, organizationId, receiptPath.filename(), branchId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt access is required in this branch");
        }
        Path directory = receiptRoot.resolve(organizationId.toString()).normalize();
        Path file = directory.resolve(receiptPath.filename()).normalize();
        if (!file.startsWith(directory) || !Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt image was not uploaded or is unavailable");
        }
    }

    private boolean ownsPendingUpload(User actor, Long organizationId, String filename, Long branchId) {
        return branchId != null && Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM receipt_uploads
                    WHERE organization_id = ? AND branch_id = ? AND user_id = ? AND filename = ?)
                """, Boolean.class, organizationId, branchId, actor.getId(), filename));
    }

    private String receiptUrl(Long organizationId, String filename) {
        return "/api/expenses/receipts/" + organizationId + "/" + filename;
    }

    private String validateImage(byte[] bytes) throws IOException {
        if (bytes.length < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is not a supported receipt image");
        }
        String extension;
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) {
            extension = "jpg";
        } else if ((bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47
                && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A) {
            extension = "png";
        } else {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only PNG and JPEG receipts are supported");
        }

        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt file is not a valid image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > MAX_IMAGE_PIXELS) {
                    throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Receipt image dimensions are too large");
                }
                String detectedFormat = reader.getFormatName().toLowerCase(Locale.ROOT);
                boolean matchingFormat = extension.equals("png")
                        ? detectedFormat.equals("png")
                        : detectedFormat.equals("jpeg") || detectedFormat.equals("jpg");
                if (!matchingFormat || reader.read(0) == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt image is invalid or corrupted");
                }
            } finally {
                reader.dispose();
            }
        }
        return extension;
    }

    private OcrResult runOcr(Path imagePath, byte[] imageBytes, String originalFilename) {
        try {
            Tesseract tesseract = new Tesseract();
            if (tessdataPath != null && !tessdataPath.isBlank()) {
                tesseract.setDatapath(tessdataPath);
            }
            tesseract.setLanguage("eng");
            String text = tesseract.doOCR(imagePath.toFile());
            if (text == null || text.isBlank()) {
                LOGGER.warn("Tesseract returned no text; using embedded-text receipt fallback");
                return new OcrResult(extractFallbackText(imageBytes, originalFilename), false);
            }
            return new OcrResult(text, true);
        } catch (Throwable t) {
            LOGGER.warn("Tesseract is unavailable; using receipt text fallback", t);
            return new OcrResult(extractFallbackText(imageBytes, originalFilename), false);
        }
    }

    private String extractFallbackText(byte[] imageBytes, String originalFilename) {
        String filenameText = "";
        if (originalFilename != null && !originalFilename.isBlank()) {
            int separator = Math.max(originalFilename.lastIndexOf('/'), originalFilename.lastIndexOf('\\'));
            String filename = originalFilename.substring(separator + 1);
            int extensionSeparator = filename.lastIndexOf('.');
            if (extensionSeparator > 0) {
                filename = filename.substring(0, extensionSeparator);
            }
            filenameText = filename.replaceAll("_+", "\n");
            if (filename.matches(".*[_-].*") || filename.matches(".*\\d.*")) {
                return filenameText;
            }
        }
        String embeddedText = extractEmbeddedText(imageBytes);
        return embeddedText.isBlank() ? filenameText : embeddedText;
    }

    private String extractEmbeddedText(byte[] imageBytes) {
        String encoded = new String(imageBytes, StandardCharsets.ISO_8859_1);
        Matcher matcher = EMBEDDED_TEXT.matcher(encoded);
        List<String> fragments = new ArrayList<>();
        while (matcher.find() && fragments.size() < 30) {
            String fragment = matcher.group().trim();
            if (fragment.length() >= 4) fragments.add(fragment);
        }
        return String.join("\n", fragments);
    }

    private ParsedReceipt parseText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return new ParsedReceipt(null, null, null, "General");
        }
        String normalized = rawText.replace('\u00A0', ' ');
        String vendor = findVendor(normalized);
        BigDecimal amount = findAmount(normalized);
        LocalDate expenseDate = findDate(normalized);
        return new ParsedReceipt(vendor, amount, expenseDate, suggestCategory(normalized));
    }

    private String findVendor(String rawText) {
        for (String line : rawText.split("\\R")) {
            String candidate = line.trim().replaceAll("\\s{2,}", " ");
            if (candidate.length() < 3 || candidate.length() > 200) continue;
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (lower.matches(".*\\b(receipt|invoice|tax invoice|date|total|subtotal|amount due)\\b.*")
                    || lower.matches(".*\\d{2,}.*")) continue;
            return candidate;
        }
        return null;
    }

    private BigDecimal findAmount(String rawText) {
        for (String line : rawText.split("\\R")) {
            Matcher total = TOTAL_AMOUNT.matcher(line);
            if (total.find()) return parseAmount(total.group(1));
        }
        BigDecimal largest = null;
        for (String line : rawText.split("\\R")) {
            String lower = line.toLowerCase(Locale.ROOT);
            if (DATE_VALUE.matcher(line).find()
                    || lower.contains("invoice #")
                    || lower.contains("receipt #")
                    || lower.contains("phone")
                    || lower.contains("tax rate")) {
                continue;
            }
            Matcher matcher = ANY_AMOUNT.matcher(line);
            while (matcher.find()) {
                BigDecimal candidate = parseAmount(matcher.group(1));
                if (candidate != null && (largest == null || candidate.compareTo(largest) > 0)) {
                    largest = candidate;
                }
            }
        }
        return largest;
    }

    private BigDecimal parseAmount(String amountText) {
        try {
            String normalized = amountText;
            int lastComma = normalized.lastIndexOf(',');
            int lastDot = normalized.lastIndexOf('.');
            if (lastComma >= 0 && lastDot >= 0) {
                if (lastComma > lastDot) {
                    normalized = normalized.replace(".", "").replace(',', '.');
                } else {
                    normalized = normalized.replace(",", "");
                }
            } else if (lastComma >= 0) {
                int decimalDigits = normalized.length() - lastComma - 1;
                normalized = decimalDigits == 2
                        ? normalized.replace(',', '.') : normalized.replace(",", "");
            } else if (lastDot >= 0 && normalized.length() - lastDot - 1 == 3) {
                normalized = normalized.replace(".", "");
            }
            BigDecimal amount = new BigDecimal(normalized);
            return amount.signum() > 0 ? amount.setScale(2, RoundingMode.HALF_UP) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private LocalDate findDate(String rawText) {
        Matcher matcher = DATE_VALUE.matcher(rawText);
        while (matcher.find()) {
            String value = matcher.group();
            List<DateTimeFormatter> formats = List.of(
                    DateTimeFormatter.ISO_LOCAL_DATE,
                    DateTimeFormatter.ofPattern("M/d/uuuu"),
                    DateTimeFormatter.ofPattern("M-d-uuuu"),
                    DateTimeFormatter.ofPattern("d/M/uuuu"),
                    DateTimeFormatter.ofPattern("d-M-uuuu"),
                    DateTimeFormatter.ofPattern("M/d/uu"),
                    DateTimeFormatter.ofPattern("M-d-uu"));
            for (DateTimeFormatter format : formats) {
                try {
                    LocalDate date = LocalDate.parse(value, format);
                    if (!date.isAfter(LocalDate.now())) return date;
                } catch (DateTimeParseException ignored) {
                    // Try the next supported receipt date format.
                }
            }
        }
        return null;
    }

    private String suggestCategory(String rawText) {
        String lower = rawText.toLowerCase(Locale.ROOT);
        if (containsAny(lower, "uber", "lyft", "hotel", "airline", "taxi", "travel")) return "Travel";
        if (containsAny(lower, "electric", "water bill", "gas bill", "utility", "internet")) return "Utilities";
        if (containsAny(lower, "subscription", "software", "license", "cloud", "saas")) return "Software";
        if (containsAny(lower, "office", "stationery", "paper", "printer", "supplies")) return "Office Supplies";
        if (containsAny(lower, "restaurant", "cafe", "coffee", "meal", "food")) return "Meals";
        return CATEGORIES.get(CATEGORIES.size() - 1);
    }

    private boolean containsAny(String text, String... values) {
        for (String value : values) {
            if (text.contains(value)) return true;
        }
        return false;
    }

    private BigDecimal confidence(String rawText, ParsedReceipt parsed) {
        BigDecimal score = BigDecimal.ZERO;
        if (parsed.vendor() != null) score = score.add(new BigDecimal("0.2500"));
        if (parsed.amount() != null) score = score.add(new BigDecimal("0.4000"));
        if (parsed.expenseDate() != null) score = score.add(new BigDecimal("0.2500"));
        if (rawText != null && rawText.trim().length() >= 30) score = score.add(new BigDecimal("0.1000"));
        return score.min(BigDecimal.ONE).setScale(4, RoundingMode.HALF_UP);
    }

    private ReceiptPath parseReceiptUrl(String url) {
        if (url == null || !url.matches("^/api/expenses/receipts/\\d+/[0-9a-f]{32}\\.(?:png|jpg)$")) {
            return null;
        }
        String[] parts = url.split("/");
        try {
            return new ReceiptPath(Long.parseLong(parts[4]), parts[5]);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private boolean isValidFilename(String filename) {
        return filename != null && filename.matches("^[0-9a-f]{32}\\.(?:png|jpg)$");
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    public record ReceiptFile(byte[] content, String contentType) { }
    private record OcrResult(String text, boolean nativeOcrAvailable) { }
    private record ParsedReceipt(String vendor, BigDecimal amount, LocalDate expenseDate, String category) { }
    private record ReceiptPath(Long organizationId, String filename) { }
}
