package com.example.moler.dto.Oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Fields left null are not changed.
// numriITelefonit changes the client's phone number (empty string removes it).
// ambienti / pershkrimi sent as an empty string removes it.
// idProjektit links the offer to a project; hiqProjektin = true removes the link.
// dataSkadimit sets the expiry date; hiqDataSkadimit = true removes it.
// The status is changed with PATCH /ofertat/{id}/statusi, not here.
public record PerditesoOfertenRequest(
        String numriITelefonit,
        String lokacioni,
        BigDecimal siperfaqja,
        String ambienti,
        String pershkrimi,
        BigDecimal pagesa,
        Integer tvsh,
        Long idProjektit,
        Boolean hiqProjektin,
        LocalDateTime dataSkadimit,
        Boolean hiqDataSkadimit
) {
}
