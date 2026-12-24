
package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.security.BranchScope;
import com.logicore.olgax.common.security.CurrentUserAccess;
import com.logicore.olgax.intelligence.service.ClientPortalService;
import com.logicore.olgax.payment.dto.BankSlipResponse;
import com.logicore.olgax.payment.dto.BankSlipReviewRequest;
import com.logicore.olgax.payment.dto.RecordPaymentRequest;
import com.logicore.olgax.payment.dto.PaymentResponse;
import com.logicore.olgax.payment.entity.BankSlip;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.BankSlipRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class BankSlipService {

    private static final long MAX_FILE_SIZE =
            5L * 1024 * 1024;

    private static final long MAX_PIXELS =
            20_000_000L;

    private final BankSlipRepository bankSlipRepository;
    private final InvoiceRepository invoiceRepository;
    private final ClientPortalService clientPortalService;
    private final UserRepository userRepository;
    private final CurrentUserAccess currentUserAccess;
    private final PaymentService paymentService;
    private final String tessdataPath;
    @Value("${app.ocr.executable:tesseract}")
    private String ocrExecutable = "tesseract";

    public BankSlipService(
            BankSlipRepository bankSlipRepository,
            InvoiceRepository invoiceRepository,
            ClientPortalService clientPortalService,
            UserRepository userRepository,
            CurrentUserAccess currentUserAccess,
            PaymentService paymentService,
            @Value("${app.ocr.tessdata-path:}")
            String tessdataPath) {

        this.bankSlipRepository = bankSlipRepository;
        this.invoiceRepository = invoiceRepository;
        this.clientPortalService = clientPortalService;
        this.userRepository = userRepository;
        this.currentUserAccess = currentUserAccess;
        this.paymentService = paymentService;
        this.tessdataPath = tessdataPath;
    }

    // Client uploads a slip for their own invoice.
    @Transactional
    public BankSlipResponse upload(
            String email,
            Long invoiceId,
            MultipartFile file) {

        Client client =
                clientPortalService.resolveClient(email);

        Long organizationId =
                client.getOrganization().getId();

        Invoice invoice = invoiceRepository
                .findByIdAndOrganizationIdAndClientId(
                        invoiceId,
                        organizationId,
                        client.getId())
                .filter(Invoice::isVisibleInPortal)
                .orElseThrow(() -> error(
                        HttpStatus.NOT_FOUND,
                        "Invoice not found"));

        if (invoice.getStatus() != Invoice.InvoiceStatus.SENT
                && invoice.getStatus()
                != Invoice.InvoiceStatus.PARTIALLY_PAID
                && invoice.getStatus()
                != Invoice.InvoiceStatus.OVERDUE) {

            throw error(
                    HttpStatus.CONFLICT,
                    "Invoice is not eligible for payment");
        }

        if (invoice.outstanding().signum() <= 0) {
            throw error(
                    HttpStatus.CONFLICT,
                    "Invoice has no outstanding balance");
        }

        ValidatedImage image = validateImage(file);

        BankSlip slip = new BankSlip();

        slip.setOrganizationId(organizationId);
        slip.setBranchId(invoice.getBranchId());
        slip.setInvoiceId(invoice.getId());
        slip.setClientId(client.getId());

        slip.setOriginalFilename(
                safeFilename(file.getOriginalFilename()));

        slip.setContentType(image.contentType());
        slip.setImageData(image.bytes());
        slip.setStatus(BankSlip.Status.PENDING);

        extractOcr(slip, image.image());

        return BankSlipResponse.from(
                bankSlipRepository.save(slip));
    }

    // Client can only view their own submissions.
    @Transactional(readOnly = true)
    public List<BankSlipResponse> clientList(String email) {

        Client client =
                clientPortalService.resolveClient(email);

        return bankSlipRepository
                .findAllByOrganizationIdAndClientIdOrderByUploadedAtDesc(
                        client.getOrganization().getId(),
                        client.getId())
                .stream()
                .map(BankSlipResponse::from)
                .toList();
    }

    // Admin can view slips within the permitted scope.
    @Transactional(readOnly = true)
    public List<BankSlipResponse> adminList(String email) {

        User actor = requireAdmin(email);

        return bankSlipRepository
                .findAllByOrganizationIdOrderByUploadedAtDesc(
                        actor.getOrganization().getId())
                .stream()
                .filter(slip -> hasBranchAccess(actor, slip))
                .map(BankSlipResponse::from)
                .toList();
    }

    // Admin can view the original uploaded image.
    @Transactional(readOnly = true)
    public SlipImage readImage(String email, Long id) {

        User actor = requireAdmin(email);

        BankSlip slip = bankSlipRepository
                .findByIdAndOrganizationId(
                        id,
                        actor.getOrganization().getId())
                .filter(item -> hasBranchAccess(actor, item))
                .orElseThrow(() -> error(
                        HttpStatus.NOT_FOUND,
                        "Bank slip not found"));

        return new SlipImage(
                slip.getImageData(),
                slip.getContentType());
    }

    // Review is locked to prevent duplicate approvals.
    @Transactional
    public BankSlipResponse review(
            String email,
            Long id,
            BankSlipReviewRequest request,
            String ipAddress) {

        User actor = requireAdmin(email);

        BankSlip slip = bankSlipRepository
                .findForReview(
                        id,
                        actor.getOrganization().getId())
                .filter(item -> hasBranchAccess(actor, item))
                .orElseThrow(() -> error(
                        HttpStatus.NOT_FOUND,
                        "Bank slip not found"));

        if (slip.getStatus() != BankSlip.Status.PENDING) {
            throw error(
                    HttpStatus.CONFLICT,
                    "Bank slip has already been reviewed");
        }

        if (request.approved() == null) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "Review decision is required");
        }

        String note = normalize(request.reviewNote());

        if (note == null || note.length() > 1000) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "A valid review note is required");
        }

        if (!request.approved()) {

            slip.setStatus(BankSlip.Status.REJECTED);

        } else {

            validateApproval(request);

            String reference =
                    request.paymentReference().strip();

            Invoice invoice = invoiceRepository
                    .findForPaymentByIdAndOrganizationId(
                            slip.getInvoiceId(),
                            slip.getOrganizationId())
                    .orElseThrow(() -> error(
                            HttpStatus.NOT_FOUND,
                            "Invoice not found"));

            if (!Objects.equals(
                    invoice.getClient().getId(),
                    slip.getClientId())
                    || !Objects.equals(
                    invoice.getBranchId(),
                    slip.getBranchId())) {

                throw error(
                        HttpStatus.CONFLICT,
                        "Invoice ownership has changed");
            }

            RecordPaymentRequest paymentRequest =
                    new RecordPaymentRequest(
                            slip.getInvoiceId(),
                            request.amount(),
                            Payment.PaymentMethod.BANK_TRANSFER,
                            reference,
                            "Verified bank slip #" + slip.getId(),
                            request.paymentDate(),
                            "BANK-SLIP-" + slip.getId());

            PaymentResponse payment =
                    paymentService.record(
                            email,
                            paymentRequest,
                            ipAddress);

            if (payment.status() != Payment.PaymentStatus.COMPLETED
                    && payment.status() != Payment.PaymentStatus.PARTIAL) {

                throw error(
                        HttpStatus.CONFLICT,
                        "Payment requires further investigation");
            }

            slip.setAmount(request.amount());
            slip.setPaymentReference(reference);
            slip.setPaymentDate(request.paymentDate());
            slip.setPaymentId(payment.id());
            slip.setStatus(BankSlip.Status.APPROVED);
        }

        slip.setReviewNote(note);
        slip.setReviewedBy(actor.getId());
        slip.setReviewedAt(LocalDateTime.now());

        return BankSlipResponse.from(
                bankSlipRepository.save(slip));
    }

    private void validateApproval(
            BankSlipReviewRequest request) {

        if (request.amount() == null
                || request.amount().compareTo(
                new BigDecimal("0.01")) < 0
                || request.amount().scale() > 4
                || request.amount().precision()
                - request.amount().scale() > 15) {

            throw error(
                    HttpStatus.BAD_REQUEST,
                    "A valid payment amount is required");
        }

        String reference =
                normalize(request.paymentReference());

        if (reference == null || reference.length() > 255) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "Payment reference is required");
        }

        if (request.paymentDate() == null
                || request.paymentDate().isAfter(LocalDate.now())) {

            throw error(
                    HttpStatus.BAD_REQUEST,
                    "A valid payment date is required");
        }
    }

    private User requireAdmin(String email) {

        User actor = userRepository
                .findByEmailIgnoreCase(email)
                .filter(User::isEnabled)
                .filter(user -> user.getRole() == RoleType.ADMIN)
                .orElseThrow(() -> error(
                        HttpStatus.FORBIDDEN,
                        "Admin access is required"));

        return actor;
    }

    private boolean hasBranchAccess(
            User actor,
            BankSlip slip) {

        Long organizationId =
                actor.getOrganization().getId();

        if (!Objects.equals(
                organizationId,
                slip.getOrganizationId())) {
            return false;
        }

        BranchScope scope = BranchScope.current();

        if (scope == null
                || !Objects.equals(
                scope.organizationId(),
                organizationId)) {
            return false;
        }

        if (scope.selectedBranchId() != null
                && !Objects.equals(
                scope.selectedBranchId(),
                slip.getBranchId())) {
            return false;
        }

        return currentUserAccess
                .permittedBranches(actor, organizationId)
                .stream()
                .anyMatch(branch ->
                        Objects.equals(
                                branch.getId(),
                                slip.getBranchId()));
    }

    private ValidatedImage validateImage(
            MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "Bank slip image is required");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw error(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Maximum image size is 5 MB");
        }

        try {
            byte[] bytes = file.getBytes();

            try (ImageInputStream stream =
                         ImageIO.createImageInputStream(
                                 new ByteArrayInputStream(bytes))) {

                if (stream == null) {
                    throw error(
                            HttpStatus.BAD_REQUEST,
                            "Invalid image");
                }

                Iterator<ImageReader> readers =
                        ImageIO.getImageReaders(stream);

                if (!readers.hasNext()) {
                    throw error(
                            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                            "Only JPEG and PNG images are allowed");
                }

                ImageReader reader = readers.next();

                try {
                    reader.setInput(stream, true, true);

                    String format = reader.getFormatName()
                            .toLowerCase(Locale.ROOT);

                    if (!format.equals("png")
                            && !format.equals("jpeg")
                            && !format.equals("jpg")) {

                        throw error(
                                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                                "Only JPEG and PNG images are allowed");
                    }

                    long pixels =
                            (long) reader.getWidth(0)
                                    * reader.getHeight(0);

                    if (pixels <= 0 || pixels > MAX_PIXELS) {
                        throw error(
                                HttpStatus.PAYLOAD_TOO_LARGE,
                                "Image dimensions are too large");
                    }

                    BufferedImage image = reader.read(0);

                    if (image == null) {
                        throw error(
                                HttpStatus.BAD_REQUEST,
                                "Invalid image");
                    }

                    String contentType = format.equals("png")
                            ? "image/png"
                            : "image/jpeg";

                    return new ValidatedImage(
                            bytes,
                            contentType,
                            image);

                } finally {
                    reader.dispose();
                }
            }

        } catch (IOException exception) {

            throw error(
                    HttpStatus.BAD_REQUEST,
                    "Unable to read bank slip image");
        }
    }

    // OCR is advisory only, never payment confirmation.
    private void extractOcr(
            BankSlip slip,
            BufferedImage image) {

        Path tempImage = null;
        Path tempOutput = null;
        Process process = null;

        slip.setOcrRawText(null);
        slip.setOcrConfidence(null);

        try {
            tempImage = Files.createTempFile(
                    "bank-slip-", ".png");

            tempOutput = Files.createTempFile(
                    "bank-slip-ocr-", ".txt");

            if (!ImageIO.write(
                    image, "png", tempImage.toFile())) {
                return;
            }

            List<String> command = new ArrayList<>();

            command.add(ocrExecutable);
            command.add(tempImage.toString());
            command.add("stdout");
            command.add("-l");
            command.add("eng");
            command.add("--psm");
            command.add("6");

            if (tessdataPath != null
                    && !tessdataPath.isBlank()) {

                command.add("--tessdata-dir");
                command.add(tessdataPath);
            }

            process = new ProcessBuilder(command)
                    .redirectOutput(tempOutput.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();

            boolean completed = process.waitFor(
                    20, TimeUnit.SECONDS);

            if (!completed) {
                process.destroyForcibly();
                return;
            }

            if (process.exitValue() != 0) {
                return;
            }

            try (var reader = Files.newBufferedReader(
                    tempOutput, StandardCharsets.UTF_8)) {

                char[] buffer = new char[10000];
                int count = 0;

                while (count < buffer.length) {
                    int n = reader.read(
                            buffer, count, buffer.length - count);

                    if (n == -1) {
                        break;
                    }

                    count += n;
                }
                String text = normalize(
                        new String(buffer, 0, count));

                slip.setOcrRawText(text);
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

        } catch (IOException | RuntimeException exception) {

            // OCR failure must not prevent manual review.
            slip.setOcrRawText(null);

        } finally {

            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }

            if (tempImage != null) {
                try {
                    Files.deleteIfExists(tempImage);
                } catch (IOException ignored) {
                    // Temporary file cleanup failed.
                }
            }

            if (tempOutput != null) {
                try {
                    Files.deleteIfExists(tempOutput);
                } catch (IOException ignored) {
                    // Temporary file cleanup failed.
                }
            }
        }
    }

    private String safeFilename(String filename) {

        if (filename == null || filename.isBlank()) {
            return "bank-slip";
        }

        String safe = filename
                .replace('\\', '/');

        safe = safe.substring(
                safe.lastIndexOf('/') + 1);

        safe = safe.replaceAll("\\p{Cntrl}", "");

        if (safe.isBlank()) {
            return "bank-slip";
        }

        return safe.substring(
                0,
                Math.min(safe.length(), 255));
    }

    private String normalize(String value) {

        return value == null || value.isBlank()
                ? null
                : value.strip();
    }

    private ResponseStatusException error(
            HttpStatus status,
            String message) {

        return new ResponseStatusException(
                status,
                message);
    }

    private record ValidatedImage(
            byte[] bytes,
            String contentType,
            BufferedImage image) {
    }

    public record SlipImage(
            byte[] bytes,
            String contentType) {
    }
}
