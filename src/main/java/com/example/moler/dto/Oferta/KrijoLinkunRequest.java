package com.example.moler.dto.Oferta;

// Optional body of POST /ofertat/{id}/link.
// rigjenero = true creates a new token; the old link stops working.
public record KrijoLinkunRequest(Boolean rigjenero) {
}
