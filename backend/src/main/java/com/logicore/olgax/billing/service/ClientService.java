package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.dto.ClientRequest;
import com.logicore.olgax.billing.dto.ClientResponse;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

/**
 * Provides the client service service for the Billing module.
 *
 * @author Olgax development team
 */
@Service
public class ClientService {

    private final ClientRepository clientRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

/**
 * Executes the client service operation for this service.
 * @param clientRepository input supplied for the operation
 * @param invoiceRepository input supplied for the operation
 * @param userRepository input supplied for the operation
 * @param auditLogService input supplied for the operation
 */
    public ClientService(
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            UserRepository userRepository,
            AuditLogService auditLogService) {
        this.clientRepository = clientRepository;
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

/**
 * Executes the list operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<ClientResponse> list(String email) {
        User actor = getActor(email);
        return clientRepository.findAllByOrganizationIdOrderByNameAsc(actor.getOrganization().getId())
                .stream().filter(Client::isActive).map(this::response).toList();
    }

/**
 * Executes the list operation for this service.
 * @param email input supplied for the operation
 * @param search input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<ClientResponse> list(String email, String search) {
        List<ClientResponse> clients = list(email);
        if (search == null || search.isBlank()) {
            return clients;
        }
        String normalized = search.trim().toLowerCase();
        return clients.stream()
                .filter(client -> client.name().toLowerCase().contains(normalized)
                        || (client.email() != null && client.email().toLowerCase().contains(normalized)))
                .toList();
    }

/**
 * Executes the get operation for this service.
 * @param email input supplied for the operation
 * @param clientId input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public ClientResponse get(String email, Long clientId) {
        Client client = getClient(getActor(email).getOrganization().getId(), clientId);
        return response(client);
    }

/**
 * Executes the create operation for this service.
 * @param email input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public ClientResponse create(String email, ClientRequest request, String ipAddress) {
        User actor = getActor(email);
        ensureClientEmailAvailable(actor, request.email(), null);
        Client client = Client.create(
                actor.getOrganization(),
                request.name().trim(),
                normalize(request.email()),
                normalize(request.phone()),
                normalize(request.address()),
                normalize(request.taxNo()));
        requireInvitation(request);
        Client saved = clientRepository.save(client);
        auditLogService.record(
                "CLIENT_CREATED", actor, "Client", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(saved);
    }

/**
 * Executes the update operation for this service.
 * @param email input supplied for the operation
 * @param clientId input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public ClientResponse update(String email, Long clientId, ClientRequest request, String ipAddress) {
        User actor = getActor(email);
        Client client = getClient(actor.getOrganization().getId(), clientId);
        ensureClientEmailAvailable(actor, request.email(), clientId);
        client.setName(request.name().trim());
        client.setEmail(normalize(request.email()));
        client.setPhone(normalize(request.phone()));
        client.setAddress(normalize(request.address()));
        client.setTaxNo(normalize(request.taxNo()));
        requireInvitation(request);
        auditLogService.record(
                "CLIENT_UPDATED", actor, "Client", client.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(client);
    }

/**
 * Executes the delete operation for this service.
 * @param email input supplied for the operation
 * @param clientId input supplied for the operation
 * @param ipAddress input supplied for the operation
 */
    @Transactional
    public void delete(String email, Long clientId, String ipAddress) {
        User actor = getActor(email);
        Client client = getClient(actor.getOrganization().getId(), clientId);
        client.setActive(false);
        if (client.getPortalUser() != null) {
            client.getPortalUser().setStatus(User.UserStatus.LOCKED);
            userRepository.save(client.getPortalUser());
        }
        auditLogService.record(
                "CLIENT_ARCHIVED", actor, "Client", client.getId().toString(),
                ipAddress, null, null, "SUCCESS");
    }

    private void requireInvitation(ClientRequest request) {
        if (request.createPortalAccount()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Create a portal invitation from the client profile");
        }
    }

    private void ensureClientEmailAvailable(
            User actor, String email, Long currentClientId) {
        if (email == null || email.isBlank()) {
            return;
        }
        if (clientRepository.existsByEmailIgnoreCaseAndOrganizationId(
                email.trim(), actor.getOrganization().getId())) {
            Client existing = clientRepository.findFirstByEmailIgnoreCaseAndOrganizationId(
                    email.trim(), actor.getOrganization().getId()).orElse(null);
            if (existing != null && !existing.getId().equals(currentClientId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A client with this email already exists");
            }
        }
    }

    private ClientResponse response(Client client) {
        List<Invoice> invoices = invoiceRepository.findAllByOrganizationIdAndClientIdOrderByIssueDateDesc(
                client.getOrganization().getId(), client.getId());
        BigDecimal totalBilled = BigDecimal.ZERO;
        BigDecimal outstanding = BigDecimal.ZERO;
        for (Invoice invoice : invoices) {
            if (invoice.getStatus() == Invoice.InvoiceStatus.DRAFT
                    || invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED) {
                continue;
            }
            totalBilled = totalBilled.add(invoice.getGrandTotal());
            if (invoice.getStatus() != Invoice.InvoiceStatus.PAID) {
                outstanding = outstanding.add(invoice.getGrandTotal().subtract(invoice.getAmountPaid()).max(BigDecimal.ZERO));
            }
        }
        return new ClientResponse(
                client.getId(), client.getName(), client.getEmail(), client.getPhone(), client.getAddress(),
                client.getTaxNo(), client.getLatePaymentCount(), totalBilled, outstanding,
                client.getPortalUser() != null, client.getCreatedAt());
    }

    private Client getClient(Long organizationId, Long clientId) {
        return clientRepository.findByIdAndOrganizationId(clientId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", clientId));
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
