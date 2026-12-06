package com.example.moler.dto.Oferta;

import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;
import com.example.moler.model.projekti;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Manager / client / project fields are null if they are not set.
// numriITelefonitKlientit is null when the client has no phone number.
// dataPranimit / dataAnulimit are set by the DB when statusi becomes "a" / "r".
// linkUrl is the public link for the client (null until POST /ofertat/{id}/link).
public record OfertaResponse(
        Long id,
        String emriMenaxherit,
        String mbiemriMenaxherit,
        Long idKlientit,
        String emriKlientit,
        String mbiemriKlientit,
        String numriITelefonitKlientit,
        Long idProjektit,
        String emriProjektit,
        String lokacioni,
        BigDecimal siperfaqja,
        String ambienti,
        String pershkrimi,
        BigDecimal pagesa,
        Integer tvsh,
        String statusi,
        LocalDateTime dataSkadimit,
        LocalDateTime dataPranimit,
        LocalDateTime dataAnulimit,
        String pershkrimiAnulimit,
        LocalDateTime dataKrijimit,
        String linkUrl,
        LocalDateTime dataShikimit
) {

    public static OfertaResponse from(Oferta o) {
        return from(o, null);
    }

    public static OfertaResponse from(Oferta o, String linkUrl) {
        menaxheri m = o.getMenaxheri();
        klienti k = o.getKlienti();
        projekti p = o.getProjekti();

        return new OfertaResponse(
                o.getId(),
                m != null ? m.getEmri() : null,
                m != null ? m.getMbiemri() : null,
                k != null ? k.getId() : null,
                k != null ? k.getEmri() : null,
                k != null ? k.getMbiemri() : null,
                k != null ? k.getNumriITelefonit() : null,
                p != null ? p.getId() : null,
                p != null ? p.getEmri() : null,
                o.getLokacioni(),
                o.getSiperfaqja(),
                o.getAmbienti(),
                o.getPershkrimi(),
                o.getPagesa(),
                o.getTvsh(),
                o.getStatusi(),
                o.getDataSkadimit(),
                o.getDataPranimit(),
                o.getDataAnulimit(),
                o.getPershkrimiAnulimit(),
                o.getDataKrijimit(),
                linkUrl,
                o.getDataShikimit()
        );
    }
}
