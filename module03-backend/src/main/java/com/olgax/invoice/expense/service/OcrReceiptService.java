
package com.olgax.invoice.expense.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.expense.dto.OcrExtractionResponse;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;

@Service
public class OcrReceiptService {

    private static final String TESSERACT =
            "C:\\Program Files\\Tesseract-OCR\\tesseract.exe";

    private static final long MAX_SIZE =
            5 * 1024 * 1024;

    public OcrExtractionResponse extract(
            MultipartFile file) {

        if (file.isEmpty()) {
            throw new BadRequestException(
                    "Receipt image is required");
        }

        if (file.getSize() > MAX_SIZE) {
            throw new BadRequestException(
                    "Image size must not exceed 5 MB");
        }

        String contentType = file.getContentType();

        if (!"image/jpeg".equals(contentType) &&
                !"image/png".equals(contentType)) {

            throw new BadRequestException(
                    "Only JPG and PNG images are supported");
        }

        Path folder = null;
        Process process = null;

        try {

            folder = Files.createTempDirectory("receipt-");

            Path image = folder.resolve("receipt.png");

            var decoded = ImageIO.read(
                    file.getInputStream());

            if (decoded == null) {
                throw new BadRequestException(
                        "Invalid receipt image");
            }

            ImageIO.write(decoded, "png", image.toFile());

            Path output = folder.resolve("result");

            ProcessBuilder builder = new ProcessBuilder(
                    TESSERACT,
                    image.toString(),
                    output.toString(),
                    "-l", "eng",
                    "--psm", "6",
                    "tsv"
            );

            builder.redirectErrorStream(true);
            builder.redirectOutput(
                    folder.resolve("ocr.log").toFile());

            process = builder.start();

            if (!process.waitFor(30, TimeUnit.SECONDS)) {

                process.destroyForcibly();

                throw new BadRequestException(
                        "OCR processing timed out");
            }

            if (process.exitValue() != 0) {

                throw new IllegalStateException(
                        "Tesseract OCR failed");
            }

            String tsv = Files.readString(
                    folder.resolve("result.tsv"));

            return parseResult(tsv);

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Unable to process receipt", ex);

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "OCR processing interrupted", ex);

        } finally {

            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }

            if (folder != null) {

                try (var paths = Files.walk(folder)) {

                    paths.sorted(
                                    java.util.Comparator.reverseOrder())
                            .forEach(path -> {

                                try {
                                    Files.deleteIfExists(path);
                                } catch (IOException ignored) {
                                }
                            });

                } catch (IOException ignored) {
                }
            }
        }
    }

    private OcrExtractionResponse parseResult(String tsv) {

        StringBuilder text = new StringBuilder();

        double confidenceTotal = 0;
        int wordCount = 0;

        String previousLine = "";

        for (String row : tsv.split("\\R")) {

            String[] columns = row.split("\\t", 12);

            if (columns.length < 12 ||
                    !"5".equals(columns[0])) {
                continue;
            }

            String word = columns[11].strip();

            if (word.isEmpty()) {
                continue;
            }

            double confidence =
                    Double.parseDouble(columns[10]);

            if (confidence < 0) {
                continue;
            }

            String line = columns[1] + "-" +
                    columns[2] + "-" +
                    columns[3] + "-" +
                    columns[4];

            if (!line.equals(previousLine)) {

                text.append("\n");
                previousLine = line;
            }

            text.append(word).append(" ");

            confidenceTotal += confidence;
            wordCount++;
        }

        String rawText = text.toString().strip();

        BigDecimal confidence = wordCount == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(
                        confidenceTotal / wordCount / 100)
                .setScale(4, RoundingMode.HALF_UP);

        String vendor = extractVendor(rawText);

        BigDecimal amount = extractAmount(rawText);

        LocalDate date = extractDate(rawText);

        String category = suggestCategory(rawText);

        boolean requiresManualCheck =
                confidence.compareTo(
                        new BigDecimal("0.7500")) < 0
                        || vendor == null
                        || amount == null
                        || date == null
                        || (date != null &&
                        date.isAfter(LocalDate.now()));

        return new OcrExtractionResponse(
                vendor,
                amount,
                date,
                category,
                rawText,
                confidence,
                requiresManualCheck
        );
    }

    private String extractVendor(String text) {

        for (String line : text.split("\\R")) {

            if (!line.isBlank()) {
                return line.strip();
            }
        }

        return null;
    }

    private BigDecimal extractAmount(String text) {

        Pattern pattern = Pattern.compile(
                "(?im)^\\s*(?:grand\\s+total|total\\s+amount|amount\\s+paid|total)\\s*[:=]?\\s*(?:LKR|Rs\\.?|USD|\\$)?\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)\\s*$"
        );

        Matcher matcher = pattern.matcher(text);

        BigDecimal amount = null;

        while (matcher.find()) {

            amount = new BigDecimal(
                    matcher.group(1).replace(",", ""));
        }

        return amount != null && amount.signum() > 0
                ? amount : null;
    }

    private LocalDate extractDate(String text) {

        Matcher matcher = Pattern.compile(
                "\\b(\\d{4}-\\d{2}-\\d{2}|\\d{2}/\\d{2}/\\d{4})\\b"
        ).matcher(text);

        while (matcher.find()) {

            String value = matcher.group(1);

            try {

                if (value.contains("/")) {

                    return LocalDate.parse(
                            value,
                            DateTimeFormatter.ofPattern(
                                            "dd/MM/uuuu")
                                    .withResolverStyle(
                                            java.time.format.ResolverStyle.STRICT));
                }

                return LocalDate.parse(value);

            } catch (Exception ignored) {
            }
        }

        return null;
    }

    private String suggestCategory(String text) {

        String value =
                text.toLowerCase(Locale.ROOT);

        if (value.contains("dialog") ||
                value.contains("internet") ||
                value.contains("electricity") ||
                value.contains("water bill")) {

            return "Utilities";
        }

        if (value.contains("microsoft") ||
                value.contains("software") ||
                value.contains("subscription")) {

            return "Software";
        }

        if (value.contains("taxi") ||
                value.contains("fuel") ||
                value.contains("transport")) {

            return "Travel";
        }

        if (value.contains("restaurant") ||
                value.contains("food") ||
                value.contains("cafe")) {

            return "Meals";
        }

        if (value.contains("stationery") ||
                value.contains("office supplies")) {

            return "Office Supplies";
        }

        return "General";
    }
}
