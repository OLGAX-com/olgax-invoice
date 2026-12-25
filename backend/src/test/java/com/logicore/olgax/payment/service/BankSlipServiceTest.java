package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.security.CurrentUserAccess;
import com.logicore.olgax.intelligence.service.ClientPortalService;
import com.logicore.olgax.payment.entity.BankSlip;
import com.logicore.olgax.payment.repository.BankSlipRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankSlipServiceTest {

    @Mock
    private BankSlipRepository bankSlipRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private ClientPortalService clientPortalService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CurrentUserAccess currentUserAccess;

    @Mock
    private PaymentService paymentService;

    @Mock
    private Client client;

    @Mock
    private Organization organization;

    @Mock
    private Invoice invoice;

    private BankSlipService service;

    private static final String CLIENT_EMAIL =
            "client@example.test";

    @BeforeEach
    void setUp() {

        service = new BankSlipService(
                bankSlipRepository,
                invoiceRepository,
                clientPortalService,
                userRepository,
                currentUserAccess,
                paymentService,
                "");

        // Simulate an unavailable OCR executable.
        // Tests must not depend on a local installation.
        ReflectionTestUtils.setField(
                service,
                "ocrExecutable",
                "missing-tesseract-test-executable");
    }

    private void mockClient() {

        when(clientPortalService.resolveClient(CLIENT_EMAIL))
                .thenReturn(client);

        when(client.getOrganization())
                .thenReturn(organization);

        when(organization.getId()).thenReturn(1L);
        when(client.getId()).thenReturn(1L);
    }

    private void mockPayableInvoice() {

        mockClient();

        when(invoiceRepository
                .findByIdAndOrganizationIdAndClientId(
                        2L, 1L, 1L))
                .thenReturn(Optional.of(invoice));

        when(invoice.isVisibleInPortal())
                .thenReturn(true);

        when(invoice.getStatus())
                .thenReturn(Invoice.InvoiceStatus.SENT);

        when(invoice.outstanding())
                .thenReturn(new BigDecimal("328.00"));
    }

    @Test
    void rejectsEmptyBankSlipImage() {

        mockPayableInvoice();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.png",
                "image/png",
                new byte[0]);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.upload(
                        CLIENT_EMAIL, 2L, file));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verifyNoInteractions(
                bankSlipRepository, paymentService);
    }

    @Test
    void rejectsUnsupportedFileType() {

        mockPayableInvoice();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "invalid.txt",
                "text/plain",
                "Invalid image".getBytes(
                        java.nio.charset.StandardCharsets.UTF_8));

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.upload(
                        CLIENT_EMAIL, 2L, file));

        assertEquals(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                exception.getStatusCode());

        verifyNoInteractions(
                bankSlipRepository, paymentService);
    }

    @Test
    void rejectsInvoiceNotOwnedByClient() {

        mockClient();

        when(invoiceRepository
                .findByIdAndOrganizationIdAndClientId(
                        99L, 1L, 1L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.upload(
                        CLIENT_EMAIL, 99L, null));

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verifyNoInteractions(
                bankSlipRepository, paymentService);
    }

    @Test
    void savesPendingSlipWhenOcrFails() throws Exception {

        mockPayableInvoice();

        when(invoice.getId()).thenReturn(2L);
        when(invoice.getBranchId()).thenReturn(1L);

        BufferedImage image = new BufferedImage(
                100, 100, BufferedImage.TYPE_INT_RGB);

        ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        ImageIO.write(image, "png", output);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bank-slip.png",
                "image/png",
                output.toByteArray());

        when(bankSlipRepository.save(any(BankSlip.class)))
                .thenAnswer(invocation -> {

                    BankSlip slip =
                            invocation.getArgument(0);

                    slip.setId(10L);

                    return slip;
                });

        var response = service.upload(
                CLIENT_EMAIL, 2L, file);

        assertEquals(
                BankSlip.Status.PENDING,
                response.status());

        assertNull(response.ocrRawText());
        assertNull(response.paymentId());
        assertTrue(response.requiresManualCheck());

        verify(bankSlipRepository)
                .save(any(BankSlip.class));

        verifyNoInteractions(paymentService);
    }

    @Test
    void clientCanListOwnBankSlips() {

        mockClient();

        when(bankSlipRepository
                .findAllByOrganizationIdAndClientIdOrderByUploadedAtDesc(
                        1L, 1L))
                .thenReturn(List.of());

        assertTrue(
                service.clientList(CLIENT_EMAIL).isEmpty());

        verify(bankSlipRepository)
                .findAllByOrganizationIdAndClientIdOrderByUploadedAtDesc(
                        1L, 1L);
    }

    @Test
    void preventsClientFromAccessingAdminList() {

        User user = mock(User.class);

        when(userRepository
                .findByEmailIgnoreCase(CLIENT_EMAIL))
                .thenReturn(Optional.of(user));

        when(user.isEnabled()).thenReturn(true);
        when(user.getRole()).thenReturn(RoleType.CLIENT);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.adminList(CLIENT_EMAIL));

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode());

        verifyNoInteractions(
                bankSlipRepository, paymentService);
    }
}