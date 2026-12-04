package com.example.moler.dto.Oferta;

import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Manager / client fields are null if the manager or client is not set.
// numriITelefonitKlientit is null when the client has no phone number.
public record OfertaResponse(
        Long id,
        String emriMenaxherit,
        String mbiemriMenaxherit,
        Long idKlientit,
        String emriKlientit,
        String mbiemriKlientit,
        String numriITelefonitKlientit,
        String lokacioni,
        BigDecimal siperfaqja,
        String ambienti,
        String pershkrimi,
        BigDecimal pagesa,
        Integer tvsh,
        LocalDateTime dataKrijimit
) {

    public static OfertaResponse from(Oferta o) {
        menaxheri m = o.getMenaxheri();
        klienti k = o.getKlienti();

        return new OfertaResponse(
                o.getId(),
                m != null ? m.getEmri() : null,
                m != null ? m.getMbiemri() : null,
                k != null ? k.getId() : null,
                k != null ? k.getEmri() : null,
                k != null ? k.getMbiemri() : null,
                k != null ? k.getNumriITelefonit() : null,
                o.getLokacioni(),
                o.getSiperfaqja(),
                o.getAmbienti(),
                o.getPershkrimi(),
                o.getPagesa(),
                o.getTvsh(),
                o.getDataKrijimit()
        );
    }
}
