package com.example.moler.dto.Oferta;

public record LinkuOfertesResponse(
        String url,
        String token,
        OfertaResponse oferta
) {
}
