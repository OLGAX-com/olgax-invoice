package com.logicore.olgax.intelligence.dto;

import java.util.List;

public record AssistantQueryResponse(
        String answer,
        boolean outOfScope,
        List<AssistantInvoiceReferenceDto> referencedInvoices) {
}
