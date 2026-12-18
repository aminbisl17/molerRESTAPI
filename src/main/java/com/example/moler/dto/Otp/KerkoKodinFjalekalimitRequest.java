package com.example.moler.dto.Otp;

/** POST /auth/fjalekalimi/kodi — lloji: "menaxher" | "puntor" (login button); the code goes to the account's phone. */
public record KerkoKodinFjalekalimitRequest(String lloji, String username) {
}
