package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.payment.dto.ExpenseRequest;
import com.logicore.olgax.payment.entity.Expense;
import com.logicore.olgax.payment.repository.ExpenseRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OcrReceiptService ocrReceiptService;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private User user;

    @Mock
    private Organization organization;

    private ExpenseService service;

    private static final String EMAIL = "admin@example.test";

    @BeforeEach
    void setUp() {
        service = new ExpenseService(
                expenseRepository,
                userRepository,
                ocrReceiptService,
                auditLogService
        );

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));
    }

    @Test
    void normalizesLowercaseCategoryFilter() {
        when(user.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(9L);

        when(expenseRepository.findOrganizationExpenses(
                9L, "Travel", null, null, null))
                .thenReturn(List.of());

        service.list(EMAIL, "travel", null, null, null);

        verify(expenseRepository).findOrganizationExpenses(
                9L, "Travel", null, null, null);
    }

    @Test
    void normalizesUppercaseCategoryFilter() {
        when(user.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(9L);

        when(expenseRepository.findOrganizationExpenses(
                9L, "Software", null, null, null))
                .thenReturn(List.of());

        service.list(EMAIL, "SOFTWARE", null, null, null);

        verify(expenseRepository).findOrganizationExpenses(
                9L, "Software", null, null, null);
    }

    @Test
    void removesWhitespaceFromCategoryFilter() {
        when(user.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(9L);

        when(expenseRepository.findOrganizationExpenses(
                9L, "Office Supplies", null, null, null))
                .thenReturn(List.of());

        service.list(
                EMAIL, "  office supplies  ", null, null, null);

        verify(expenseRepository).findOrganizationExpenses(
                9L, "Office Supplies", null, null, null);
    }

    @Test
    void rejectsUnsupportedCategory() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.list(
                        EMAIL, "Unknown", null, null, null)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(expenseRepository);
    }

    @Test
    void acceptsBlankCategoryAsNoFilter() {
        when(user.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(9L);

        when(expenseRepository.findOrganizationExpenses(
                9L, null, null, null, null))
                .thenReturn(List.of());

        service.list(EMAIL, "   ", null, null, null);

        verify(expenseRepository).findOrganizationExpenses(
                9L, null, null, null, null);
    }

    @Test
    void savesExpenseWithNormalizedCategory() {
        when(user.getOrganization()).thenReturn(organization);
        when(organization.getId()).thenReturn(9L);

        ExpenseRequest request = new ExpenseRequest(
                "Test Vendor",
                new BigDecimal("100.00"),
                LocalDate.now(),
                "  travel  ",
                null,
                null,
                null,
                false,
                false,
                null,
                true,
                LocalDate.now(),
                1L,
                null
        );

        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> {
                    Expense expense = invocation.getArgument(0);
                    expense.setId(1L);
                    expense.setCreatedAt(
                            java.time.LocalDateTime.now());
                    return expense;
                });

        service.create(EMAIL, request, "127.0.0.1");

        verify(expenseRepository).save(
                argThat(expense ->
                        "Travel".equals(expense.getCategory()))
        );
    }
}