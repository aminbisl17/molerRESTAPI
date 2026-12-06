package com.example.moler.dto.Oferta;

import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * What the client sees on the public link. Only these fields: no internal ids
 * except the offer number, no client phone, no project, no tenant info.
 * tvshShuma = round(pagesa * tvsh / 100, 2) (0 when there is no VAT); totali = pagesa + tvshShuma.
 */
public record PublicOfertaResponse(
        Long id,
        String lokacioni,
        BigDecimal siperfaqja,
        String ambienti,
        String pershkrimi,
        BigDecimal pagesa,
        Integer tvsh,
        BigDecimal tvshShuma,
        BigDecimal totali,
        String statusi,
        LocalDateTime dataKrijimit,
        LocalDateTime dataSkadimit,
        LocalDateTime dataPranimit,
        LocalDateTime dataAnulimit,
        String pershkrimiAnulimit,
        Klienti klienti,
        Kompania kompania,
        Menaxheri menaxheri
) {

    public record Klienti(String emri, String mbiemri) {}

    public record Kompania(String emri) {}

    public record Menaxheri(String emri, String mbiemri, String numriITelefonit) {}

    public static PublicOfertaResponse from(Oferta o, String emriKompanise) {

        BigDecimal pagesa = o.getPagesa() == null ? BigDecimal.ZERO : o.getPagesa();
        Integer tvsh = o.getTvsh();

        BigDecimal tvshShuma = tvsh == null || tvsh <= 0
                ? BigDecimal.ZERO.setScale(2)
                : pagesa.multiply(BigDecimal.valueOf(tvsh))
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        klienti k = o.getKlienti();
        menaxheri m = o.getMenaxheri();

        return new PublicOfertaResponse(
                o.getId(),
                o.getLokacioni(),
                o.getSiperfaqja(),
                o.getAmbienti(),
                o.getPershkrimi(),
                pagesa,
                tvsh,
                tvshShuma,
                pagesa.add(tvshShuma).setScale(2, RoundingMode.HALF_UP),
                o.getStatusi(),
                o.getDataKrijimit(),
                o.getDataSkadimit(),
                o.getDataPranimit(),
                o.getDataAnulimit(),
                o.getPershkrimiAnulimit(),
                k == null ? null : new Klienti(k.getEmri(), k.getMbiemri()),
                new Kompania(emriKompanise),
                m == null ? null : new Menaxheri(m.getEmri(), m.getMbiemri(), m.getNumriTelefonit())
        );
    }
}
