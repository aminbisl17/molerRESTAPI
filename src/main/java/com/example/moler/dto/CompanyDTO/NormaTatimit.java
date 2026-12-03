package com.example.moler.dto.CompanyDTO;

import java.math.BigDecimal;

/** One flat tax rate of the company, in percent (e.g. 18.00). */
public record NormaTatimit(
        BigDecimal perqindja,      // rate used: the company's own, else the legal one (null if neither is set)
        BigDecimal standarde,      // legal rate from dbo.tatimet valid today (null if not set)
        boolean personalizuar      // true = the company set its own rate
) {}
