package com.example.moler.dto.CompanyDTO;

import java.util.List;

/**
 * The company's tax rates valid today. They are applied only when the matching
 * flag is on (tvshEnabled for tvsh, payrollEnabled for pension + TAP).
 * TAP brackets are set by law and cannot be changed by the company.
 */
public record TatimetEKompanise(
        NormaTatimit tvsh,
        NormaTatimit pensioniPuntori,
        NormaTatimit pensioniPunedhenesi,
        List<KllapaTap> tap
) {}
