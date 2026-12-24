package com.logicore.olgax.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;

/**
 * Provides the invoice issue snapshot entity for the Billing module.
 *
 * @author Olgax development team
 */
@Embeddable
@Getter
public class InvoiceIssueSnapshot {
    @Column(length = 200)
    private String issuerName;
    @Column(length = 1000)
    private String issuerAddress;
    @Column(length = 255)
    private String issuerEmail;
    @Column(length = 100)
    private String issuerTaxId;
    @Column(columnDefinition = "LONGTEXT")
    private String issuerBankDetails;
    @Column(length = 3)
    private String issuedCurrency;
    @Column(length = 200)
    private String billedName;
    @Column(length = 255)
    private String billedEmail;
    @Column(length = 1000)
    private String billedAddress;
    @Column(length = 100)
    private String billedTaxNo;

    public static InvoiceIssueSnapshot capture(Invoice invoice) {
        var issuer = invoice.getOrganization();
        var client = invoice.getClient();
        InvoiceIssueSnapshot snapshot = new InvoiceIssueSnapshot();
        snapshot.issuerName = issuer.getName();
        snapshot.issuerAddress = issuer.getAddress();
        snapshot.issuerEmail = issuer.getEmail();
        snapshot.issuerTaxId = issuer.getTaxId();
        snapshot.issuerBankDetails = issuer.getBankDetails();
        snapshot.issuedCurrency = invoice.getDraftCurrency();
        snapshot.billedName = client.getName();
        snapshot.billedEmail = client.getEmail();
        snapshot.billedAddress = client.getAddress();
        snapshot.billedTaxNo = client.getTaxNo();
        return snapshot;
    }
}
