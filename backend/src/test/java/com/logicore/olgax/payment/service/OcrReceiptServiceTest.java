package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.payment.dto.OcrExtractionResponse;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OcrReceiptServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private User user;

    @Mock
    private Organization organization;

    @Test
    void nativeOcrFailureReturnsManualReviewExtraction(@TempDir Path tempDirectory) throws Exception {
        when(userRepository.findByEmailIgnoreCase("staff@example.test")).thenReturn(Optional.of(user));
        when(user.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(25L);

        ByteArrayOutputStream imageOutput = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", imageOutput);
        byte[] image = imageOutput.toByteArray();
        MockMultipartFile upload = new MockMultipartFile(
                "file", "Corner_Market_54.25.png", "image/png", image);
        Path receiptDirectory = tempDirectory.resolve("uploads").resolve("receipts");
        OcrReceiptService service = new OcrReceiptService(
                userRepository, expenseRepository, org.mockito.Mockito.mock(org.springframework.jdbc.core.JdbcTemplate.class),
                receiptDirectory.toString(), "");

        OcrExtractionResponse result = service.extract("staff@example.test", upload);

        assertNotNull(result.receiptImageUrl());
        assertTrue(result.requiresManualCheck());
        assertTrue(result.confidenceScore().compareTo(new java.math.BigDecimal("0.7500")) < 0);
        String fileName = result.receiptImageUrl().substring(result.receiptImageUrl().lastIndexOf('/') + 1);
        assertTrue(Files.isRegularFile(receiptDirectory.resolve("25").resolve(fileName)));
        assertTrue(Files.isDirectory(receiptDirectory));
        assertEquals("Corner", result.vendor());
        assertEquals(new java.math.BigDecimal("54.25"), result.amount());
        assertEquals("General", result.suggestedCategory());
    }
}
