package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.dto.ClientRequest;
import com.logicore.olgax.billing.dto.ClientResponse;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.repository.QuotationRepository;
import com.logicore.olgax.intelligence.service.NotificationService;
import com.logicore.olgax.intelligence.entity.NotificationAlert;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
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
    private final QuotationRepository quotationRepository;
    private final NotificationService notificationService;
    private final JdbcTemplate jdbc;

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
            AuditLogService auditLogService,
            QuotationRepository quotationRepository,
            NotificationService notificationService,
            JdbcTemplate jdbc) {
        this.clientRepository = clientRepository;
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.quotationRepository = quotationRepository;
        this.notificationService = notificationService;
        this.jdbc = jdbc;
    }

/**
 * Executes the list operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<ClientResponse> list(String email) {
        return list(email, null, false);
    }

    @Transactional(readOnly = true)
    public List<ClientResponse> list(String email, String search) {
        return list(email, search, false);
    }

    @Transactional(readOnly = true)
    public List<ClientResponse> list(String email, String search, boolean archived) {
        User actor = getActor(email);
        return clientRepository.findAllByOrganizationIdOrderByNameAsc(actor.getOrganization().getId())
                .stream()
                .filter(client -> client.isArchived() == archived)
                .filter(client -> {
                    if (search == null || search.isBlank()) return true;
                    String normalized = search.trim().toLowerCase();
                    return client.getName().toLowerCase().contains(normalized)
                            || (client.getEmail() != null && client.getEmail().toLowerCase().contains(normalized));
                })
                .map(this::response).toList();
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
        if (request.email() != null && !request.email().isBlank()) {
            clientRepository.findAllByEmailIgnoreCase(request.email().trim()).stream()
                    .filter(existing -> existing.getOrganization().getId().equals(actor.getOrganization().getId()))
                    .filter(Client::isArchived)
                    .forEach(existing -> {
                        deleteDependents(existing.getId());
                        clientRepository.delete(existing);
                    });
            clientRepository.findFirstByEmailIgnoreCaseAndOrganizationId(
                            request.email().trim(), actor.getOrganization().getId())
                    .ifPresent(existing -> {
                        if (!existing.isArchived()) {
                            throw new ResponseStatusException(HttpStatus.CONFLICT,
                                    "An active client with this email already exists");
                        }
                    });
            var archived = clientRepository.findFirstByEmailIgnoreCaseAndOrganizationId(
                            request.email().trim(), actor.getOrganization().getId())
                    .filter(Client::isArchived).orElse(null);
            if (archived != null) {
                archived.setArchived(false);
                archived.setName(request.name().trim());
                archived.setPhone(normalize(request.phone()));
                archived.setAddress(normalize(request.address()));
                archived.setTaxNo(normalize(request.taxNo()));
                requireInvitation(request);
                User previousPortalUser = archived.getPortalUser();
                linkPortalUser(archived);
                Client restored = clientRepository.save(archived);
                notifyPortalConnection(actor, restored, previousPortalUser);
                auditLogService.record("CLIENT_RESTORED", actor, "Client", restored.getId().toString(),
                        ipAddress, null, null, "SUCCESS");
                return response(restored);
            }
        }
        ensureClientEmailAvailable(actor, request.email(), null);
        Client client = Client.create(
                actor.getOrganization(),
                request.name().trim(),
                normalize(request.email()),
                normalize(request.phone()),
                normalize(request.address()),
                normalize(request.taxNo()));
        requireInvitation(request);
        linkPortalUser(client);
        Client saved = clientRepository.save(client);
        if (saved.getPortalUser() != null) {
            notificationService.createClientNotification(saved.getPortalUser(), saved, null,
                    NotificationAlert.AlertType.SECURITY_ALERT,
                    "Client portal connected",
                    "You have been connected as a client to " + actor.getOrganization().getName());
        }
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
        User previousPortalUser = client.getPortalUser();
        linkPortalUser(client);
        clientRepository.save(client);
        notifyPortalConnection(actor, client, previousPortalUser);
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
        deleteDependents(clientId);
        clientRepository.delete(client);
        auditLogService.record(
                "CLIENT_DELETED", actor, "Client", clientId.toString(),
                ipAddress, null, null, "SUCCESS");
    }

    private void deleteDependents(Long clientId) {
        jdbc.update("UPDATE payments p JOIN invoices i ON i.id = p.invoice_id SET p.original_payment_id = NULL WHERE i.client_id = ?", clientId);
        jdbc.update("DELETE FROM payments WHERE invoice_id IN (SELECT id FROM invoices WHERE client_id = ?)", clientId);
        jdbc.update("DELETE FROM invoice_items WHERE invoice_id IN (SELECT id FROM invoices WHERE client_id = ?)", clientId);
        jdbc.update("DELETE FROM invoice_deliveries WHERE invoice_id IN (SELECT id FROM invoices WHERE client_id = ?)", clientId);
        jdbc.update("DELETE FROM notification_alerts WHERE invoice_id IN (SELECT id FROM invoices WHERE client_id = ?)", clientId);
        jdbc.update("DELETE FROM invoices WHERE client_id = ?", clientId);
        jdbc.update("DELETE FROM quotation_items WHERE quotation_id IN (SELECT id FROM quotations WHERE client_id = ?)", clientId);
        jdbc.update("DELETE FROM notification_alerts WHERE client_id = ?", clientId);
        jdbc.update("UPDATE access_invitations SET client_id = NULL WHERE client_id = ?", clientId);
        jdbc.update("DELETE FROM quotations WHERE client_id = ?", clientId);
    }

    @Transactional
    public ClientResponse archive(String email, Long clientId, String ipAddress) {
        User actor = getActor(email);
        Client client = getClient(actor.getOrganization().getId(), clientId);
        client.setArchived(true);
        clientRepository.save(client);
        auditLogService.record("CLIENT_ARCHIVED", actor, "Client", clientId.toString(),
                ipAddress, null, null, "SUCCESS");
        return response(client);
    }

    @Transactional
    public ClientResponse restore(String email, Long clientId, String ipAddress) {
        User actor = getActor(email);
        Client client = getClient(actor.getOrganization().getId(), clientId);
        client.setArchived(false);
        clientRepository.save(client);
        auditLogService.record("CLIENT_RESTORED", actor, "Client", clientId.toString(),
                ipAddress, null, null, "SUCCESS");
        return response(client);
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
                client.getPortalUser() != null, client.getPortalUser() != null,
                hasPendingInvitation(client), client.isArchived(), client.getCreatedAt());
    }

    private boolean hasPendingInvitation(Client client) {
        if (client.getPortalUser() != null || client.getEmail() == null) return false;
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM access_invitations
                WHERE client_id = ? AND accepted_at IS NULL AND expires_at > CURRENT_TIMESTAMP(6)
                """, Integer.class, client.getId());
        return count != null && count > 0;
    }

    private void linkPortalUser(Client client) {
        if (client.getEmail() == null || client.getEmail().isBlank()) {
            client.setPortalUser(null);
            return;
        }
        userRepository.findByEmailIgnoreCaseAndRole(client.getEmail().trim(), RoleType.CLIENT)
                .ifPresentOrElse(client::setPortalUser, () -> {
                    User currentPortalUser = client.getPortalUser();
                    if (currentPortalUser != null
                            && !client.getEmail().equalsIgnoreCase(currentPortalUser.getEmail())) {
                        client.setPortalUser(null);
                    }
                });
    }

    private void notifyPortalConnection(User actor, Client client, User previousPortalUser) {
        User linkedUser = client.getPortalUser();
        if (linkedUser != null && (previousPortalUser == null
                || !java.util.Objects.equals(previousPortalUser.getId(), linkedUser.getId()))) {
            notificationService.createClientNotification(linkedUser, client, null,
                    NotificationAlert.AlertType.SECURITY_ALERT,
                    "Client portal connected",
                    "You have been connected as a client to " + actor.getOrganization().getName());
        }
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
