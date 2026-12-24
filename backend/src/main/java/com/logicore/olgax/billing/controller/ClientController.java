package com.logicore.olgax.billing.controller;

import com.logicore.olgax.billing.dto.ClientRequest;
import com.logicore.olgax.billing.dto.ClientResponse;
import com.logicore.olgax.billing.service.ClientService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Provides the client controller controller for the Billing module.
 *
 * @author Olgax development team
 */
@RestController
@RequestMapping("/api/clients")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @GetMapping
    public List<ClientResponse> list(
            Authentication authentication,
            @RequestParam(required = false) String search) {
        return clientService.list(authentication.getName(), search);
    }

    @PostMapping
    public ResponseEntity<ClientResponse> create(
            Authentication authentication,
            @Valid @RequestBody ClientRequest request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                clientService.create(authentication.getName(), request, servletRequest.getRemoteAddr()));
    }

    @GetMapping("/{id}")
    public ClientResponse get(Authentication authentication, @PathVariable Long id) {
        return clientService.get(authentication.getName(), id);
    }

    @PutMapping("/{id}")
    public ClientResponse update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody ClientRequest request,
            HttpServletRequest servletRequest) {
        return clientService.update(authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            Authentication authentication,
            @PathVariable Long id,
            HttpServletRequest servletRequest) {
        clientService.delete(authentication.getName(), id, servletRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }
}
