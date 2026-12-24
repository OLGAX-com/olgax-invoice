package com.logicore.olgax.billing.controller;

import com.logicore.olgax.billing.dto.DiscountDto;
import com.logicore.olgax.billing.dto.PricingItemDto;
import com.logicore.olgax.billing.dto.PricingRecommendationResponse;
import com.logicore.olgax.billing.dto.TaxDto;
import com.logicore.olgax.billing.service.PricingCatalogService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Provides the pricing controller controller for the Billing module.
 *
 * @author Olgax development team
 */
@RestController
@RequestMapping("/api/pricing")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class PricingController {

    private final PricingCatalogService pricingCatalogService;

    public PricingController(PricingCatalogService pricingCatalogService) {
        this.pricingCatalogService = pricingCatalogService;
    }

    @GetMapping("/items")
    public List<PricingItemDto> listItems(Authentication authentication) {
        return pricingCatalogService.listItems(authentication.getName());
    }

    @PostMapping("/items")
    public ResponseEntity<PricingItemDto> createItem(
            Authentication authentication,
            @Valid @RequestBody PricingItemDto request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pricingCatalogService.createItem(
                authentication.getName(), request, servletRequest.getRemoteAddr()));
    }

    @PutMapping("/items/{id}")
    public PricingItemDto updateItem(
            Authentication authentication, @PathVariable Long id,
            @Valid @RequestBody PricingItemDto request, HttpServletRequest servletRequest) {
        return pricingCatalogService.updateItem(
                authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @DeleteMapping("/items/{id}")
    public ResponseEntity<Void> deleteItem(
            Authentication authentication, @PathVariable Long id, HttpServletRequest servletRequest) {
        pricingCatalogService.deleteItem(authentication.getName(), id, servletRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/discounts")
    public List<DiscountDto> listDiscounts(Authentication authentication) {
        return pricingCatalogService.listDiscounts(authentication.getName());
    }

    @PostMapping("/discounts")
    public ResponseEntity<DiscountDto> createDiscount(
            Authentication authentication, @Valid @RequestBody DiscountDto request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pricingCatalogService.createDiscount(
                authentication.getName(), request, servletRequest.getRemoteAddr()));
    }

    @PutMapping("/discounts/{id}")
    public DiscountDto updateDiscount(
            Authentication authentication, @PathVariable Long id,
            @Valid @RequestBody DiscountDto request, HttpServletRequest servletRequest) {
        return pricingCatalogService.updateDiscount(
                authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @DeleteMapping("/discounts/{id}")
    public ResponseEntity<Void> deleteDiscount(
            Authentication authentication, @PathVariable Long id, HttpServletRequest servletRequest) {
        pricingCatalogService.deleteDiscount(authentication.getName(), id, servletRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/taxes")
    public List<TaxDto> listTaxes(Authentication authentication) {
        return pricingCatalogService.listTaxes(authentication.getName());
    }

    @PostMapping("/taxes")
    public ResponseEntity<TaxDto> createTax(
            Authentication authentication, @Valid @RequestBody TaxDto request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pricingCatalogService.createTax(
                authentication.getName(), request, servletRequest.getRemoteAddr()));
    }

    @PutMapping("/taxes/{id}")
    public TaxDto updateTax(
            Authentication authentication, @PathVariable Long id,
            @Valid @RequestBody TaxDto request, HttpServletRequest servletRequest) {
        return pricingCatalogService.updateTax(
                authentication.getName(), id, request, servletRequest.getRemoteAddr());
    }

    @DeleteMapping("/taxes/{id}")
    public ResponseEntity<Void> deleteTax(
            Authentication authentication, @PathVariable Long id, HttpServletRequest servletRequest) {
        pricingCatalogService.deleteTax(authentication.getName(), id, servletRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/recommendations/{clientId}")
    public PricingRecommendationResponse recommendations(
            Authentication authentication, @PathVariable Long clientId) {
        return pricingCatalogService.recommend(authentication.getName(), clientId);
    }
}
