package com.logicore.olgax.auth.repository;

import com.logicore.olgax.auth.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
}
