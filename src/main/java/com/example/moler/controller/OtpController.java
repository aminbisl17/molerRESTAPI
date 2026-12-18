package com.example.moler.controller;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.dto.Otp.KerkoKodinFjalekalimitRequest;
import com.example.moler.dto.Otp.KerkoKodinTelefonitRequest;
import com.example.moler.dto.Otp.NdryshoFjalekaliminRequest;
import com.example.moler.dto.Otp.NdryshoTelefoninRequest;
import com.example.moler.dto.Otp.VerifikoKodinFjalekalimitRequest;
import com.example.moler.service.OtpService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * OTP codes by SMS / WhatsApp (Sent.dm).
 * /auth/fjalekalimi/** : forgotten password, public (X-Tenant-ID needed, no JWT).
 * /llogaria/telefoni/** : change own phone number, manager or worker (SecurityConfig).
 */
@RestController
public class OtpController {

    private final OtpService otpService;
    private final JwtUtil jwtUtil;

    public OtpController(OtpService otpService, JwtUtil jwtUtil) {
        this.otpService = otpService;
        this.jwtUtil = jwtUtil;
    }

    // Same answer whether the username exists or not
    @PostMapping("/auth/fjalekalimi/kodi")
    public ResponseEntity<?> kerkoKodinPerFjalekalimin(@RequestBody KerkoKodinFjalekalimitRequest body) {
        otpService.dergoKodinPerFjalekalimin(body.lloji(), body.username());

        return ResponseEntity.ok(Map.of(
                "message", "Nëse llogaria ekziston, kodi u dërgua në numrin e telefonit të saj.",
                "skadonPasMinutave", OtpService.VLEFSHMERIA_MINUTA
        ));
    }

    @PostMapping("/auth/fjalekalimi/verifiko")
    public ResponseEntity<?> verifikoKodinPerFjalekalimin(@RequestBody VerifikoKodinFjalekalimitRequest body) {
        String resetToken = otpService.verifikoKodinPerFjalekalimin(
                body.lloji(), body.username(), body.kodi());

        return ResponseEntity.ok(Map.of(
                "resetToken", resetToken,
                "skadonPasMinutave", JwtUtil.PASSWORD_RESET_TOKEN_EXPIRATION / 60_000
        ));
    }

    @PostMapping("/auth/fjalekalimi/ndrysho")
    public ResponseEntity<?> ndryshoFjalekalimin(@RequestBody NdryshoFjalekaliminRequest body) {
        otpService.ndryshoFjalekalimin(body.resetToken(), body.fjalekalimiRi());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/llogaria/telefoni/kodi")
    public ResponseEntity<?> kerkoKodinPerTelefonin(
            @RequestHeader("Authorization") String authorization,
            @RequestBody KerkoKodinTelefonitRequest body
    ) {
        String token = bearer(authorization);
        if (token == null) {
            return paToken();
        }

        otpService.dergoKodinPerTelefonin(
                jwtUtil.extractRole(token), jwtUtil.extractId(token), body.numriTelefonit());

        return ResponseEntity.ok(Map.of(
                "message", "Kodi u dërgua.",
                "skadonPasMinutave", OtpService.VLEFSHMERIA_MINUTA
        ));
    }

    @PutMapping("/llogaria/telefoni")
    public ResponseEntity<?> ndryshoTelefonin(
            @RequestHeader("Authorization") String authorization,
            @RequestBody NdryshoTelefoninRequest body
    ) {
        String token = bearer(authorization);
        if (token == null) {
            return paToken();
        }

        String numri = otpService.ndryshoTelefonin(
                jwtUtil.extractRole(token), jwtUtil.extractId(token), body.numriTelefonit(), body.kodi());

        return ResponseEntity.ok(Map.of("numriTelefonit", numri));
    }

    private static String bearer(String authorization) {
        return authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7)
                : null;
    }

    private static ResponseEntity<?> paToken() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Nevoitet tokeni i autorizuar"));
    }
}
