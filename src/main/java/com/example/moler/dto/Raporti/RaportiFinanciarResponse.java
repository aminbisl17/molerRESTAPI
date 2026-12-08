package com.example.moler.dto.Raporti;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Financial report of completed projects (statusi = 'cm'). Totals are calculated by the app.
 * pagesa is without VAT; totali = pagesa + tvsh; fitimi = pagesa - kostoPuntoreve - kostoMaterialeve.
 */
public record RaportiFinanciarResponse(
        List<ProjektiFinanciar> projektet
) {

    public record ProjektiFinanciar(
            Long idProjektit,
            String emriProjektit,
            String lokacioni,
            Long idKlientit,
            String emriKlientit,
            String mbiemriKlientit,
            LocalDate dataPerfundimit,     // completion day, null if not stamped
            @JsonFormat(pattern = "HH:mm")
            LocalTime oraPerfundimit,      // completion time, null if not stamped
            BigDecimal pagesa,             // without VAT
            boolean tvshAktiv,             // company charges VAT
            BigDecimal tvshPerqindja,      // rate on the completion date, 0 when VAT is off
            BigDecimal tvsh,
            BigDecimal totali,             // pagesa + tvsh
            BigDecimal kostoPuntoreve,     // verified pagesa_sot, a day split evenly over its projects
            BigDecimal kostoMaterialeve,   // sasia x cmimi_ne_momentin_e_perdorimit
            BigDecimal fitimi
    ) {}
}
