package com.example.moler.dto.Otp;

/** POST /auth/fjalekalimi/ndrysho — resetToken from /auth/fjalekalimi/verifiko. */
public record NdryshoFjalekaliminRequest(String resetToken, String fjalekalimiRi) {
}
