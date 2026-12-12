package com.example.moler.dto.Projekti;

import com.example.moler.dto.Klienti.KlientiResponse;
import com.example.moler.dto.Oferta.OfertaResponse;
import com.example.moler.dto.Tatimet.TvshLlogaritur;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProjektiDetailsResponse(

        List<MenaxherResponse> menaxheret,

        List<PuntorResponse> puntoret,

        List<MaterialResponse> materialet,

        DetajetResponse detajet,

        // null when no client is assigned
        KlientiResponse klienti,

        // accepted offer (statusi 'a') linked to this project; null when there is none
        OfertaResponse oferta

) {

    public record MenaxherResponse(
            Long id,
            String emri,
            String mbiemri
    ) {}

    public record PuntorResponse(
            Long id,
            String emri,
            String mbiemri,
            String pozita
    ) {}

    public record MaterialResponse(
            Long idMaterialit,
            String emri,
            String kategoria,
            BigDecimal cmimi,
            BigDecimal sasia,
            BigDecimal cmimiNeMomentinEPerdorimit
    ) {}

    public record DetajetResponse(
            BigDecimal m2,
            BigDecimal pagesa,
            String pershkrimi,
            LocalDateTime ditaFillimit,
            LocalDateTime ditaAnulimit,
            LocalDateTime ditaPerfundimit,
            String pershkrimiAnulimit,
            TvshLlogaritur tvsh,   // VAT on pagesa; tvshAktiv=false and meTvsh = pagesa when the company has VAT off
            BigDecimal ePaguar   // amount paid so far, 0.00 by default
    ) {}
}