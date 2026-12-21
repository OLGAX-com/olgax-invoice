package com.logicore.olgax.auth.controller;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.service.InvitationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Provides the invitation controller controller for the Auth module.
 *
 * @author Olgax development team
 */
@RestController
public class InvitationController {
    private final InvitationService invitations;

    public InvitationController(InvitationService invitations) {
        this.invitations = invitations;
    }

    @PostMapping("/api/org/invitations")
    @PreAuthorize("hasRole('ADMIN')")
    public InvitationLink issue(Authentication authentication, @Valid @RequestBody InviteRequest request) {
        String token = invitations.issue(authentication.getName(), request.email(), request.fullName(),
                request.clientId(), request.role(), request.branchId());
        return new InvitationLink(token);
    }

    @PostMapping({"/api/auth/accept-invitation", "/api/auth/accept-invite"})
    public AcceptedInvitation accept(@Valid @RequestBody AcceptRequest request) {
        return new AcceptedInvitation(invitations.accept(request.token(), request.password()));
    }

    public record InviteRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(max = 210) String fullName,
            @Positive Long clientId,
            RoleType role,
            @Positive Long branchId) {}
    public record AcceptRequest(@NotBlank @Size(max = 64) String token,
                                @NotBlank @Size(min = 12, max = 72) String password) {}
    public record InvitationLink(String token) {}
    public record AcceptedInvitation(RoleType role) {}
}
