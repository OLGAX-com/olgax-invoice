package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.RoleType;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ClientService {

    private final ClientRepository clientRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public ClientService(
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService) {
        this.clientRepository = clientRepository;
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<ClientResponse> list(String email) {
        User actor = getActor(email);
        return clientRepository.findAllByOrganizationIdOrderByNameAsc(actor.getOrganization().getId())
                .stream().map(this::response).toList();
    }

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

    @Transactional(readOnly = true)
    public ClientResponse get(String email, Long clientId) {
        Client client = getClient(getActor(email).getOrganization().getId(), clientId);
        return response(client);
    }

    @Transactional
    public ClientResponse create(String email, ClientRequest request, String ipAddress) {
        User actor = getActor(email);
        ensureClientEmailAvailable(actor, request.email(), null, null);
        Client client = Client.create(
                actor.getOrganization(),
                request.name().trim(),
                normalize(request.email()),
                normalize(request.phone()),
                normalize(request.address()),
                normalize(request.taxNo()));
        attachPortalAccount(actor, client, request);
        Client saved = clientRepository.save(client);
        auditLogService.record(
                "CLIENT_CREATED", actor, "Client", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(saved);
    }

    @Transactional
    public ClientResponse update(String email, Long clientId, ClientRequest request, String ipAddress) {
        User actor = getActor(email);
        Client client = getClient(actor.getOrganization().getId(), clientId);
        ensureClientEmailAvailable(actor, request.email(), client.getPortalUser(), clientId);
        if (client.getPortalUser() != null && (request.email() == null || request.email().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Portal users must retain an email address");
        }
        client.setName(request.name().trim());
        client.setEmail(normalize(request.email()));
        client.setPhone(normalize(request.phone()));
        client.setAddress(normalize(request.address()));
        client.setTaxNo(normalize(request.taxNo()));
        if (client.getPortalUser() != null) {
            client.getPortalUser().setEmail(client.getEmail());
            client.getPortalUser().setFullName(client.getName());
        }
        attachPortalAccount(actor, client, request);
        auditLogService.record(
                "CLIENT_UPDATED", actor, "Client", client.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return response(client);
    }

    @Transactional
    public void delete(String email, Long clientId, String ipAddress) {
        User actor = getActor(email);
        Client client = getClient(actor.getOrganization().getId(), clientId);
        if (invoiceRepository.existsByOrganizationIdAndClientId(actor.getOrganization().getId(), clientId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Clients with invoice history cannot be deleted");
        }
        if (client.getPortalUser() != null) {
            client.getPortalUser().setStatus(User.UserStatus.LOCKED);
            userRepository.save(client.getPortalUser());
            client.setPortalUser(null);
        }
        auditLogService.record(
                "CLIENT_DELETED", actor, "Client", client.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        clientRepository.delete(client);
    }

    private void attachPortalAccount(User actor, Client client, ClientRequest request) {
        if (!request.createPortalAccount()) {
            return;
        }
        if (client.getPortalUser() != null) {
            return;
        }
        if (client.getEmail() == null || request.portalPassword() == null || request.portalPassword().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "An email and 12-character portal password are required for portal access");
        }
        if (userRepository.existsByEmailIgnoreCaseAndRole(client.getEmail(), RoleType.CLIENT)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A client portal account already uses this email");
        }
        User portalUser = User.create(
                actor.getOrganization(),
                client.getName(),
                client.getEmail(),
                passwordEncoder.encode(request.portalPassword()),
                client.getPhone(),
                RoleType.CLIENT);
        portalUser.setEmailVerified(true);
        client.setPortalUser(userRepository.save(portalUser));
    }

    private void ensureClientEmailAvailable(
            User actor, String email, User currentPortalUser, Long currentClientId) {
        if (email == null || email.isBlank()) {
            return;
        }
        User matchingUser = userRepository.findByEmailIgnoreCaseAndRole(email.trim(), RoleType.CLIENT).orElse(null);
        if (matchingUser != null && (currentPortalUser == null
                || !matchingUser.getId().equals(currentPortalUser.getId()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A client portal account already uses this email");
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
