package com.example.moler.dto.Oferta;

// Body of POST /public/oferta/{token}/refuzo (optional). Reason: max 255, empty -> null.
public record RefuzoOfertenPublicRequest(String pershkrimiAnulimit) {
}
