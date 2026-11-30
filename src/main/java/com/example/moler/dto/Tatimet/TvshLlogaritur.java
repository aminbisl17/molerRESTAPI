package com.example.moler.dto.Tatimet;

import java.math.BigDecimal;

/**
 * VAT on an amount.
 * When the company has VAT disabled, perqindja and tvsh are 0 and meTvsh = paTvsh.
 */
public record TvshLlogaritur(
        boolean tvshAktiv,      // false = company does not charge VAT (companyauth.tvsh_enabled = 0)
        BigDecimal paTvsh,      // amount without VAT
        BigDecimal perqindja,   // VAT rate used, e.g. 18.00
        BigDecimal tvsh,        // VAT amount
        BigDecimal meTvsh       // amount with VAT
) {}
