package com.example.moler.dto.Otp;

/** POST /auth/fjalekalimi/verifiko — same lloji and number as when the code was requested. */
public record VerifikoKodinFjalekalimitRequest(String lloji, String numriTelefonit, String kodi) {
}
