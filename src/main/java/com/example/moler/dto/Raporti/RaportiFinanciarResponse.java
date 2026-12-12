package com.example.moler.dto.Raporti;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Financial report of completed projects (statusi = 'cm'). VAT amount, totals and profit
 * are calculated by the app. pagesa is the amount the client has paid (e_paguar), not the
 * project price; the field name is kept for installed apps.
 */
public record RaportiFinanciarResponse(
        List<ProjektiFinanciar> projektet
) {

    public record ProjektiFinanciar(
            BigDecimal pagesa,             // projekti_detajet.e_paguar
            LocalDate dataPerfundimit,     // completion day, null if not stamped
            boolean tvshAktiv,             // company charges VAT
            BigDecimal tvshPerqindja,      // rate on the completion date, 0 when VAT is off
            BigDecimal kostoPuntoreve,     // verified pagesa_sot, a day split evenly over its projects
            BigDecimal kostoMaterialeve    // sasia x cmimi_ne_momentin_e_perdorimit
    ) {}
}
