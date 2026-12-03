package com.example.moler.dto.CompanyDTO;

import java.math.BigDecimal;
import java.util.List;

/**
 * Legal tax rates from dbo.tatimet valid today, in percent (null if not set).
 * Read-only: the company cannot change them. They apply only when the matching
 * flag is on (tvshEnabled for tvsh, payrollEnabled for pension + TAP).
 */
public record TatimetEKompanise(
        BigDecimal tvsh,
        BigDecimal pensioniPuntori,
        BigDecimal pensioniPunedhenesi,
        List<KllapaTap> tap
) {}
