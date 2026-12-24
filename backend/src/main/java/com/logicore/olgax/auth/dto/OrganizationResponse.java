package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.Organization;

/**
 * API data contract for Organization Response used in Module 1 authentication and organization-management flows.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

public record OrganizationResponse(
        Long id,
        String name,
        String email,
        String phone,
        String address,
        String taxId,
        String currency,
        String bankDetails,
        String timezone) {

    public static OrganizationResponse from(Organization organization) {
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getEmail(),
                organization.getPhone(),
                organization.getAddress(),
                organization.getTaxId(),
                organization.getCurrency(),
                organization.getBankDetails(),
                organization.getTimezone());
    }
}
