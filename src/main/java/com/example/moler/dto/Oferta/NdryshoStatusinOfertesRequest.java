package com.example.moler.dto.Oferta;

// statusi: "d" draft, "s" sent, "a" accepted, "r" rejected, "e" expired.
// pershkrimiAnulimit is optional and only kept when statusi = "r".
public record NdryshoStatusinOfertesRequest(
        String statusi,
        String pershkrimiAnulimit
) {
}
