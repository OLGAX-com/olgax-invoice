package com.olgax.invoice.payment.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import com.olgax.invoice.expense.service.OcrReceiptService;
import com.olgax.invoice.expense.service.ReceiptStorageService;
import com.olgax.invoice.payment.dto.*;
import com.olgax.invoice.payment.entity.*;
import com.olgax.invoice.payment.repository.BankSlipRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class BankSlipService {

    private final BankSlipRepository bankSlipRepository;
    private final OcrReceiptService ocrReceiptService;
    private final ReceiptStorageService receiptStorageService;
    private final PaymentService paymentService;

    // Upload and extract bank slip details.
    @Transactional
    public BankSlipResponse upload(
            Long organizationId,
            Long invoiceId,
            Long clientId,
            MultipartFile file) {

        if (organizationId == null || organizationId <= 0
                || invoiceId == null || invoiceId <= 0
                || clientId == null || clientId <= 0) {

            throw new BadRequestException(
                    "Valid organization, invoice and client IDs are required");
        }

        var extracted = ocrReceiptService.extract(file);

        String storedFileName =
                receiptStorageService.store(file);

        BankSlip slip = new BankSlip();

        slip.setOrganizationId(organizationId);
        slip.setInvoiceId(invoiceId);
        slip.setClientId(clientId);

        slip.setAmount(extracted.getAmount());

        slip.setRawText(extracted.getRawText());

        slip.setReference(
                extractReference(extracted.getRawText()));

        slip.setOcrConfidence(
                extracted.getConfidence());

        if (extracted.getExpenseDate() != null) {
            slip.setPaidAt(
                    extracted.getExpenseDate().atStartOfDay());
        }

        String originalName = file.getOriginalFilename();

        if (originalName == null || originalName.isBlank()) {
            originalName = "bank-slip";
        }

        originalName = originalName.replace('\\', '/');
        originalName = originalName.substring(
                originalName.lastIndexOf('/') + 1);

        slip.setOriginalFileName(
                originalName.substring(
                        0, Math.min(originalName.length(), 255)));

        slip.setStoredFileName(storedFileName);

        // OCR cannot verify whether money was received.
        slip.setRequiresManualCheck(true);
        slip.setStatus(BankSlipStatus.PENDING);

        return toResponse(
                bankSlipRepository.save(slip));
    }

    @Transactional(readOnly = true)
    public List<BankSlipResponse> list(
            Long organizationId) {

        return bankSlipRepository
                .findByOrganizationIdOrderByUploadedAtDesc(
                        organizationId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public BankSlipResponse getById(
            Long id, Long organizationId) {

        BankSlip slip = bankSlipRepository
                .findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Bank slip not found"));

        return toResponse(slip);
    }

    // Review and approve or reject a bank slip.
    @Transactional
    public BankSlipResponse review(
            Long id,
            Long organizationId,
            BankSlipReviewRequest request) {

        BankSlip slip = bankSlipRepository
                .findForUpdate(id, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Bank slip not found"));

        if (slip.getStatus() != BankSlipStatus.PENDING) {
            throw new BadRequestException(
                    "This bank slip has already been reviewed");
        }

        if (Boolean.FALSE.equals(request.getApproved())) {

            if (request.getReviewNote() == null
                    || request.getReviewNote().isBlank()) {

                throw new BadRequestException(
                        "Rejection reason is required");
            }

            slip.setStatus(BankSlipStatus.REJECTED);
            slip.setReviewNote(
                    request.getReviewNote().strip());
            slip.setReviewedAt(LocalDateTime.now());
            slip.setRequiresManualCheck(false);

            return toResponse(
                    bankSlipRepository.save(slip));
        }

        if (!Boolean.TRUE.equals(request.getApproved())
                || request.getAmount() == null
                || request.getAmount().signum() <= 0
                || request.getReference() == null
                || request.getReference().isBlank()
                || request.getPaidAt() == null
                || request.getPaidAt().isAfter(
                LocalDateTime.now())) {

            throw new BadRequestException(
                    "Confirmed amount, reference and payment date are required");
        }

        PaymentRequest paymentRequest =
                new PaymentRequest();

        paymentRequest.setOrganizationId(
                slip.getOrganizationId());

        paymentRequest.setInvoiceId(
                slip.getInvoiceId());

        paymentRequest.setClientId(
                slip.getClientId());

        paymentRequest.setAmount(
                request.getAmount());

        paymentRequest.setMethod(
                PaymentMethod.BANK_TRANSFER);

        paymentRequest.setReference(
                request.getReference().strip());

        paymentRequest.setPaidAt(
                request.getPaidAt());

        PaymentResponse payment =
                paymentService.recordPayment(paymentRequest);

        slip.setAmount(request.getAmount());
        slip.setReference(request.getReference().strip());
        slip.setPaidAt(request.getPaidAt());

        slip.setPaymentId(payment.getId());
        slip.setStatus(BankSlipStatus.APPROVED);
        slip.setRequiresManualCheck(false);
        slip.setReviewNote(request.getReviewNote());
        slip.setReviewedAt(LocalDateTime.now());

        return toResponse(
                bankSlipRepository.save(slip));
    }

    private String extractReference(String text) {

        if (text == null) {
            return null;
        }

        var matcher = Pattern.compile(
                "(?im)^\\s*(?:transaction\\s*(?:id|reference|ref)|reference(?:\\s*(?:number|no))?|ref\\.?|txn\\s*id)\\s*[:=#]?\\s*([A-Z0-9][A-Z0-9/_-]{2,254})\\s*$"
        ).matcher(text);

        return matcher.find()
                ? matcher.group(1)
                : null;
    }

    private BankSlipResponse toResponse(BankSlip slip) {

        return new BankSlipResponse(
                slip.getId(),
                slip.getOrganizationId(),
                slip.getInvoiceId(),
                slip.getClientId(),
                slip.getAmount(),
                slip.getReference(),
                slip.getPaidAt(),
                slip.getOriginalFileName(),
                slip.getRawText(),
                slip.getOcrConfidence(),
                slip.isRequiresManualCheck(),
                slip.getStatus(),
                slip.getPaymentId(),
                slip.getReviewNote(),
                slip.getUploadedAt(),
                slip.getReviewedAt()
        );
    }
}