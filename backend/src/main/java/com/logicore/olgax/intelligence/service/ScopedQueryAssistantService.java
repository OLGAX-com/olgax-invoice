package com.logicore.olgax.intelligence.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.intelligence.dto.AssistantInvoiceReferenceDto;
import com.logicore.olgax.intelligence.dto.AssistantQueryResponse;
import com.logicore.olgax.payment.entity.Payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Provides the scoped query assistant service service for the Intelligence module.
 *
 * @author Olgax development team
 */
@Service
public class ScopedQueryAssistantService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ScopedQueryAssistantService.class);
    private static final String ALLOWED_TOPICS =
            "I can help with your own invoices, invoice due dates and statuses, payment history, and your outstanding balance.";
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final ClientPortalService portalService;
    private final RestClient restClient;
    private final String genericApiKey;
    private final String openAiApiKey;
    private final String geminiApiKey;
    private final String openAiModel;
    private final String geminiModel;

/**
 * Executes the scoped query assistant service operation for this service.
 */
    public ScopedQueryAssistantService(
            ClientPortalService portalService,
            RestClient.Builder restClientBuilder,
            @Value("${ai.api.key:}") String genericApiKey,
            @Value("${app.ai.openai.api-key:}") String openAiApiKey,
            @Value("${app.ai.gemini.api-key:}") String geminiApiKey,
            @Value("${app.ai.openai.model:gpt-4o-mini}") String openAiModel,
            @Value("${app.ai.gemini.model:gemini-2.0-flash}") String geminiModel) {
        this.portalService = portalService;
        this.restClient = restClientBuilder.build();
        this.genericApiKey = genericApiKey;
        this.openAiApiKey = openAiApiKey;
        this.geminiApiKey = geminiApiKey;
        this.openAiModel = openAiModel;
        this.geminiModel = geminiModel;
    }

/**
 * Executes the answer operation for this service.
 * @param email input supplied for the operation
 * @param question input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public AssistantQueryResponse answer(String email, String question) {
        String normalized = question == null ? "" : question.trim();
        if (normalized.isEmpty() || normalized.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question must contain 1 to 2000 characters");
        }
        if (isOutOfScope(normalized)) {
            return new AssistantQueryResponse(ALLOWED_TOPICS, true, List.of());
        }
        Client client = portalService.resolveClient(email);
        if (isExplicitThirdPartyRequest(normalized, client.getName())) {
            return new AssistantQueryResponse(ALLOWED_TOPICS, true, List.of());
        }
        List<Invoice> invoices = portalService.ownInvoices(client);
        List<Payment> payments = portalService.ownPayments(client);
        List<AssistantInvoiceReferenceDto> references = findRelevantInvoices(normalized, invoices);
        String answer = configuredProviderAvailable()
                ? answerWithProvider(normalized, client, invoices, payments, references)
                : answerOffline(normalized, client, invoices, payments, references);
        return new AssistantQueryResponse(answer, false, references);
    }

    private boolean isOutOfScope(String question) {
        String text = question.toLowerCase(Locale.ROOT);
        return Pattern.compile("\\b(other|another|all|every|different|any)\\s+"
                        + "(clients?|customers?|companies|organizations?)\\b")
                        .matcher(text).find()
                || Pattern.compile("\\b(their|someone else'?s|everyone else'?s|another person'?s)\\s+"
                        + "(invoice|payment|balance|account)\\b")
                        .matcher(text).find()
                || Pattern.compile("\\b(list|show|give me)\\s+(?:the\\s+)?"
                        + "(clients?|customers?|organizations?|companies)\\b")
                        .matcher(text).find()
                || Pattern.compile("\\b(expense|expenses|payroll|employee|staff|supplier|vendor|internal budget)\\b")
                        .matcher(text).find()
                || Pattern.compile("\\b(company|organization|business)\\s+"
                        + "(revenue|profit|forecast|cash flow|users|clients|security|expenses|bank details|tax reports)\\b")
                        .matcher(text).find();
    }

    private boolean isExplicitThirdPartyRequest(String question, String ownClientName) {
        String ownName = ownClientName.toLowerCase(Locale.ROOT).trim();
        Pattern clientNamed = Pattern.compile(
                "\\b(?:client|customer|company|organization)\\s+(?:named|called)\\s+"
                        + "([\\p{L}\\p{N}][\\p{L}\\p{N} &'’.-]{1,60})",
                Pattern.CASE_INSENSITIVE);
        var namedMatch = clientNamed.matcher(question);
        if (namedMatch.find() && !isOwnName(namedMatch.group(1), ownName)) {
            return true;
        }
        Pattern explicitOwner = Pattern.compile(
                "\\b(?:invoice|payment|account|balance)\\s+(?:for|belonging to|belongs to)\\s+"
                        + "([\\p{L}\\p{N}][\\p{L}\\p{N} &'’.-]{1,60})",
                Pattern.CASE_INSENSITIVE);
        var ownerMatch = explicitOwner.matcher(question);
        if (ownerMatch.find()) {
            String owner = ownerMatch.group(1).trim().toLowerCase(Locale.ROOT);
            if (!isSelfReference(owner)
                    && !isOwnName(owner, ownName)) {
                return true;
            }
        }
        Pattern thirdPartySubject = Pattern.compile(
                "\\b(?:does|did|tell me about|what about|show me)\\s+"
                        + "([\\p{Lu}][\\p{L}.-]+(?:\\s+[\\p{Lu}][\\p{L}.-]+)?)\\s+"
                        + "(?:owe|invoice|payment|balance|account|pay)\\b",
                Pattern.CASE_INSENSITIVE);
        var subjectMatch = thirdPartySubject.matcher(question);
        if (subjectMatch.find()
                && !isSelfReference(subjectMatch.group(1).toLowerCase(Locale.ROOT))
                && !isOwnName(subjectMatch.group(1), ownName)) {
            return true;
        }
        Pattern possessive = Pattern.compile(
                "\\b([\\p{Lu}][\\p{L}]+(?:\\s+[\\p{Lu}][\\p{L}]+)*)['’]s\\s+"
                        + "(?:invoice|payment|balance|account)\\b");
        var possessiveMatch = possessive.matcher(question);
        return possessiveMatch.find() && !isOwnName(possessiveMatch.group(1), ownName);
    }

    private boolean isOwnName(String requestedName, String ownName) {
        String normalized = requestedName.toLowerCase(Locale.ROOT).trim();
        return !normalized.isBlank() && !ownName.isBlank()
                && (ownName.contains(normalized) || normalized.contains(ownName));
    }

    private boolean isSelfReference(String owner) {
        return owner.equals("me") || owner.startsWith("me ")
                || owner.equals("myself") || owner.startsWith("myself ")
                || owner.equals("my") || owner.startsWith("my ")
                || owner.startsWith("this client");
    }

    private String answerOffline(
            String question,
            Client client,
            List<Invoice> invoices,
            List<Payment> payments,
            List<AssistantInvoiceReferenceDto> references) {
        String text = question.toLowerCase(Locale.ROOT);
        BigDecimal outstanding = invoices.stream()
                .filter(ScopedQueryAssistantService::isOpen)
                .map(ScopedQueryAssistantService::amountDue)
                .reduce(ZERO, BigDecimal::add);
        if (text.contains("outstanding") || text.contains("balance") || text.contains("owe")) {
            return "Your outstanding invoice balance is " + formatMoney(outstanding, client) + ".";
        }
        if (text.contains("overdue") || text.contains("late")) {
            List<Invoice> overdue = invoices.stream()
                    .filter(invoice -> invoice.getStatus() == Invoice.InvoiceStatus.OVERDUE
                            || (isOpen(invoice) && invoice.getDueDate().isBefore(LocalDate.now())))
                    .toList();
            if (overdue.isEmpty()) {
                return "You have no overdue invoices.";
            }
            return "Your overdue invoices are " + overdue.stream()
                    .limit(10)
                    .map(invoice -> invoice.getInvoiceNumber() + " (" + formatMoney(amountDue(invoice), client)
                            + ", due " + invoice.getDueDate() + ")")
                    .reduce((first, second) -> first + "; " + second)
                    .orElse("none") + ".";
        }
        Invoice mentionedInvoice = findMentionedInvoice(question, invoices);
        if (mentionedInvoice != null) {
            return "Invoice " + mentionedInvoice.getInvoiceNumber() + " is "
                    + mentionedInvoice.getStatus().name() + ", due " + mentionedInvoice.getDueDate()
                    + ", with " + formatMoney(amountDue(mentionedInvoice), client) + " outstanding.";
        }
        if (text.contains("payment") || text.contains("paid")) {
            BigDecimal paid = invoices.stream().map(Invoice::getAmountPaid).reduce(ZERO, BigDecimal::add);
            long completedPayments = payments.stream()
                    .filter(payment -> payment.getStatus() == Payment.PaymentStatus.COMPLETED
                            || payment.getStatus() == Payment.PaymentStatus.PARTIAL
                            || payment.getStatus() == Payment.PaymentStatus.REFUNDED)
                    .count();
            return "Your invoices show " + formatMoney(paid, client) + " paid across " + completedPayments
                    + " payment records. Payment history is available in the portal.";
        }
        if (text.contains("due") || text.contains("upcoming")) {
            List<Invoice> upcoming = invoices.stream()
                    .filter(ScopedQueryAssistantService::isOpen)
                    .filter(invoice -> !invoice.getDueDate().isBefore(LocalDate.now()))
                    .sorted((first, second) -> first.getDueDate().compareTo(second.getDueDate()))
                    .limit(10)
                    .toList();
            if (upcoming.isEmpty()) {
                return "You have no currently outstanding invoices with a future due date.";
            }
            return "Your upcoming invoice due dates are " + upcoming.stream()
                    .map(invoice -> invoice.getInvoiceNumber() + " due " + invoice.getDueDate()
                            + " (" + formatMoney(amountDue(invoice), client) + ")")
                    .reduce((first, second) -> first + "; " + second)
                    .orElse("none") + ".";
        }
        if (invoices.isEmpty()) {
            return "There are no invoices linked to your portal account yet.";
        }
        String recentInvoices = references.stream()
                .map(reference -> reference.invoiceNumber() + " (" + reference.status() + ")")
                .reduce((first, second) -> first + ", " + second)
                .orElse("none");
        return "I can currently see " + invoices.size() + " invoices for your account. Recent invoice status: "
                + recentInvoices + ". " + ALLOWED_TOPICS;
    }

    private List<AssistantInvoiceReferenceDto> findRelevantInvoices(String question, List<Invoice> invoices) {
        String normalized = question.toLowerCase(Locale.ROOT);
        List<Invoice> relevant;
        if (normalized.contains("overdue") || normalized.contains("late")) {
            relevant = invoices.stream()
                    .filter(invoice -> invoice.getStatus() == Invoice.InvoiceStatus.OVERDUE
                            || (isOpen(invoice) && invoice.getDueDate().isBefore(LocalDate.now())))
                    .toList();
        } else {
            Invoice mentioned = findMentionedInvoice(question, invoices);
            if (mentioned != null) {
                relevant = List.of(mentioned);
            } else if (normalized.contains("balance") || normalized.contains("outstanding")) {
                relevant = invoices.stream().filter(ScopedQueryAssistantService::isOpen).toList();
            } else {
                relevant = invoices.stream().limit(5).toList();
            }
        }
        return relevant.stream().limit(10)
                .map(invoice -> new AssistantInvoiceReferenceDto(
                        invoice.getId(),
                        invoice.getInvoiceNumber(),
                        invoice.getStatus(),
                        invoice.getDueDate(),
                        amountDue(invoice)))
                .toList();
    }

    private Invoice findMentionedInvoice(String question, List<Invoice> invoices) {
        return invoices.stream()
                .filter(invoice -> Pattern.compile(
                                "(?i)(?<![a-z0-9])" + Pattern.quote(invoice.getInvoiceNumber()) + "(?![a-z0-9])")
                        .matcher(question)
                        .find())
                .findFirst()
                .orElse(null);
    }

    private boolean configuredProviderAvailable() {
        return !genericApiKey.isBlank() || !openAiApiKey.isBlank() || !geminiApiKey.isBlank();
    }

    private String answerWithProvider(
            String question,
            Client client,
            List<Invoice> invoices,
            List<Payment> payments,
            List<AssistantInvoiceReferenceDto> references) {
        String context = buildScopedContext(client, invoices, payments);
        try {
            if (!openAiApiKey.isBlank()) {
                return callOpenAi(question, context, openAiApiKey);
            }
            String apiKey = geminiApiKey.isBlank() ? genericApiKey : geminiApiKey;
            return callGemini(question, context, apiKey);
        } catch (RestClientException | ResponseStatusException exception) {
            LOGGER.warn("Configured AI provider request failed: {}", exception.getClass().getSimpleName());
            return answerOffline(question, client, invoices, payments, references);
        }
    }

    private String callOpenAi(String question, String context, String apiKey) {
        Map<String, Object> request = Map.of(
                "model", openAiModel,
                "temperature", 0.1,
                "messages", List.of(
                        Map.of("role", "system", "content", "Answer only from the provided authenticated client's data. "
                                + "Never infer or discuss other clients, organization-wide information, expenses, or data not present. "
                                + "If unknown, say so. Be concise."),
                        Map.of("role", "user", "content", "Client data:\n" + context + "\n\nQuestion: " + question)));
        JsonNode response = restClient.post()
                .uri("https://api.openai.com/v1/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .body(request)
                .retrieve()
                .body(JsonNode.class);
        String answer = response == null ? "" : response.path("choices").path(0).path("message").path("content").asText();
        if (answer.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI provider returned an empty answer");
        }
        return answer;
    }

    private String callGemini(String question, String context, String apiKey) {
        Map<String, Object> request = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of(
                        "text", "Answer only from this authenticated client's data. Never discuss other clients, "
                                + "organization-wide information, expenses, or facts not present. If unknown, say so. "
                                + "Be concise.\n\nClient data:\n" + context + "\n\nQuestion: " + question)))));
        JsonNode response = restClient.post()
                .uri(uriBuilder -> uriBuilder
                        .scheme("https")
                        .host("generativelanguage.googleapis.com")
                        .path("/v1beta/models/" + geminiModel + ":generateContent")
                        .queryParam("key", apiKey)
                        .build())
                .body(request)
                .retrieve()
                .body(JsonNode.class);
        String answer = response == null
                ? ""
                : response.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText();
        if (answer.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI provider returned an empty answer");
        }
        return answer;
    }

    private String buildScopedContext(Client client, List<Invoice> invoices, List<Payment> payments) {
        StringBuilder context = new StringBuilder("Portal client: ")
                .append(client.getName()).append("\nInvoices:\n");
        invoices.stream().limit(40).forEach(invoice -> context.append("- ")
                .append(invoice.getInvoiceNumber()).append(": status=").append(invoice.getStatus())
                .append(", issueDate=").append(invoice.getIssueDate())
                .append(", dueDate=").append(invoice.getDueDate())
                .append(", total=").append(invoice.getGrandTotal())
                .append(", paid=").append(invoice.getAmountPaid())
                .append(", due=").append(amountDue(invoice)).append('\n'));
        context.append("Payments:\n");
        payments.stream().limit(60).forEach(payment -> context.append("- invoice=")
                .append(payment.getInvoice().getInvoiceNumber())
                .append(", amount=").append(payment.getAmount())
                .append(", date=").append(payment.getPaymentDate())
                .append(", method=").append(payment.getPaymentMethod())
                .append(", status=").append(payment.getStatus()).append('\n'));
        return context.toString();
    }

    private String formatMoney(BigDecimal amount, Client client) {
        String currency = client.getOrganization().getCurrency();
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString()
                + (currency == null || currency.isBlank() ? "" : " " + currency);
    }

    private static boolean isOpen(Invoice invoice) {
        return invoice.getStatus() != Invoice.InvoiceStatus.DRAFT
                && invoice.getStatus() != Invoice.InvoiceStatus.CANCELLED
                && invoice.getStatus() != Invoice.InvoiceStatus.PAID;
    }

    private static BigDecimal amountDue(Invoice invoice) {
        return invoice.getGrandTotal().subtract(invoice.getAmountPaid()).max(ZERO);
    }
}
