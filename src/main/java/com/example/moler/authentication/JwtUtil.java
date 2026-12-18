package com.example.moler.authentication;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    private static final long ACCESS_TOKEN_EXPIRATION =
            1000L * 60 * 60 * 24;

    private static final long REFRESH_TOKEN_EXPIRATION =
            1000L * 60 * 60 * 24 * 30;

    public static final String ROLE_COMPANY = "ROLE_COMPANY";
    public static final String TYPE_COMPANY_ACCESS = "COMPANY_ACCESS";
    public static final String TYPE_COMPANY_REFRESH = "COMPANY_REFRESH";
    public static final String TYPE_PASSWORD_RESET = "PASSWORD_RESET";

    public static final long PASSWORD_RESET_TOKEN_EXPIRATION =
            1000L * 60 * 10;

    private final SecretKey key;

    public JwtUtil(@Value("${SECRET_KEY}") String secret) {
        this.key = Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );
    }

    // --------------------------------------------------
    // NORMAL ACCESS TOKEN
    // --------------------------------------------------

    public String generateToken(
            Long id,
            String username,
            String role,
            Long tenantId
    ) {
        return Jwts.builder()
                .setSubject(username)
                .claim("id", id)
                .claim("role", role)
                .claim("tenantId", tenantId)
                .setIssuedAt(new Date())
                .setExpiration(new Date(
                        System.currentTimeMillis()
                                + ACCESS_TOKEN_EXPIRATION
                ))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    // --------------------------------------------------
    // REFRESH TOKEN
    // --------------------------------------------------

    public String generateRefreshToken(
            Long id,
            String username,
            String role,
            Long tenantId
    ) {
        return Jwts.builder()
                .setSubject(username)
                .claim("id", id)
                .claim("role", role)
                .claim("tenantId", tenantId)
                .claim("type", "REFRESH")
                .setIssuedAt(new Date())
                .setExpiration(new Date(
                        System.currentTimeMillis()
                                + REFRESH_TOKEN_EXPIRATION
                ))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    // --------------------------------------------------
    // COMPANY ACCESS TOKEN
    // --------------------------------------------------

    // Company account token: role ROLE_COMPANY, bound to the company's tenant
    public String generateCompanyToken(
            Long id,
            String username,
            Long tenantId
    ) {
        return Jwts.builder()
                .setSubject(username)
                .claim("id", id)
                .claim("role", ROLE_COMPANY)
                .claim("tenantId", tenantId)
                .claim("type", TYPE_COMPANY_ACCESS)
                .setIssuedAt(new Date())
                .setExpiration(new Date(
                        System.currentTimeMillis()
                                + ACCESS_TOKEN_EXPIRATION
                ))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    // --------------------------------------------------
    // COMPANY REFRESH TOKEN
    // --------------------------------------------------

    // Only accepted by POST /auth/company/refresh. Its own type keeps it from
    // passing validateToken, validateRefreshToken or validateCompanyToken.
    public String generateCompanyRefreshToken(
            Long id,
            String username,
            Long tenantId
    ) {
        return Jwts.builder()
                .setSubject(username)
                .claim("id", id)
                .claim("role", ROLE_COMPANY)
                .claim("tenantId", tenantId)
                .claim("type", TYPE_COMPANY_REFRESH)
                .setIssuedAt(new Date())
                .setExpiration(new Date(
                        System.currentTimeMillis()
                                + REFRESH_TOKEN_EXPIRATION
                ))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    // --------------------------------------------------
    // PASSWORD RESET TOKEN (after a verified OTP code)
    // --------------------------------------------------

    // Only accepted by POST /auth/fjalekalimi/ndrysho. Its type keeps it from passing
    // validateToken (no type) or any other validator. otpId = verifikimi_otp row, used once.
    public String generatePasswordResetToken(
            Long id,
            String role,
            Long tenantId,
            Long otpId
    ) {
        return Jwts.builder()
                .setSubject(String.valueOf(id))
                .claim("id", id)
                .claim("role", role)
                .claim("tenantId", tenantId)
                .claim("otpId", otpId)
                .claim("type", TYPE_PASSWORD_RESET)
                .setIssuedAt(new Date())
                .setExpiration(new Date(
                        System.currentTimeMillis()
                                + PASSWORD_RESET_TOKEN_EXPIRATION
                ))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public boolean validatePasswordResetToken(String token) {
        try {
            return TYPE_PASSWORD_RESET.equals(
                    getClaims(token).get("type", String.class)
            );

        } catch (Exception e) {
            return false;
        }
    }

    public Long extractOtpId(String token) {
        Object otpId = getClaims(token).get("otpId");
        return otpId instanceof Number number
                ? number.longValue()
                : null;
    }

    // --------------------------------------------------
    // EXTRACT CLAIMS
    // --------------------------------------------------

    public String extractUsername(String token) {
        return getClaims(token).getSubject();
    }

    public String extractRole(String token) {
        return getClaims(token).get("role", String.class);
    }

    public Long extractId(String token) {
        Object id = getClaims(token).get("id");
        return id instanceof Number number
                ? number.longValue()
                : null;
    }

    public Long extractTenantId(String token) {
        Object tenantId = getClaims(token).get("tenantId");
        return tenantId instanceof Number number
                ? number.longValue()
                : null;
    }

    // --------------------------------------------------
    // VALIDATE NORMAL ACCESS TOKEN
    // --------------------------------------------------

    public boolean validateToken(String token) {
        try {
            Claims claims = getClaims(token);

            String type = claims.get("type", String.class);

            return type == null;

        } catch (Exception e) {
            return false;
        }
    }

    // --------------------------------------------------
    // VALIDATE REFRESH TOKEN
    // --------------------------------------------------

    public boolean validateRefreshToken(String token) {
        try {
            return "REFRESH".equals(
                    getClaims(token).get("type", String.class)
            );

        } catch (Exception e) {
            return false;
        }
    }

    // --------------------------------------------------
    // VALIDATE COMPANY TOKEN
    // --------------------------------------------------

    public boolean validateCompanyToken(String token) {
        try {
            Claims claims = getClaims(token);

            return TYPE_COMPANY_ACCESS.equals(claims.get("type", String.class))
                    && ROLE_COMPANY.equals(claims.get("role", String.class));

        } catch (Exception e) {
            return false;
        }
    }

    // --------------------------------------------------
    // VALIDATE COMPANY REFRESH TOKEN
    // --------------------------------------------------

    public boolean validateCompanyRefreshToken(String token) {
        try {
            Claims claims = getClaims(token);

            return TYPE_COMPANY_REFRESH.equals(claims.get("type", String.class))
                    && ROLE_COMPANY.equals(claims.get("role", String.class));

        } catch (Exception e) {
            return false;
        }
    }

    // --------------------------------------------------
    // PARSE JWT
    // --------------------------------------------------

    private Claims getClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
