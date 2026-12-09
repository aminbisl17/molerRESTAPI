package com.example.moler.controller;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.dto.Prezenca.AnuloPrezenceRequest;
import com.example.moler.dto.Prezenca.AplikoPrezenceRequest;
import com.example.moler.dto.Prezenca.FshiPrezenceRequest;
import com.example.moler.dto.Prezenca.PerditesoPrezenceRequest;
import com.example.moler.dto.Prezenca.VerifikoPrezenceRequest;
import com.example.moler.service.PrezencaService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/prezenca")
public class PrezencaController {

    private final PrezencaService prezencaService;
        private final JwtUtil jwtUtil;

    public PrezencaController(PrezencaService prezencaService, JwtUtil jwtUtil) {
        this.prezencaService = prezencaService;
        this.jwtUtil = jwtUtil;
    }

  
    @PostMapping("/apliko")
public ResponseEntity<?> aplikoPrezence(
        @RequestHeader("Authorization") String authorization,
        @RequestBody AplikoPrezenceRequest request) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Extract worker ID from JWT
    Long puntoriId = jwtUtil.extractId(token);

    // Apply for attendance
    prezencaService.aplikoPrezence(request, puntoriId);

    return ResponseEntity.noContent().build();
}

   
@GetMapping("/form-data")
public ResponseEntity<?> getFormData(
        @RequestHeader("Authorization") String authorization) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Extract worker ID from JWT
    Long puntoriId = jwtUtil.extractId(token);

    return ResponseEntity.ok(
            prezencaService.getFormData(puntoriId)
    );
}

@GetMapping
public ResponseEntity<?> getTeGjithaPrezencat(
        @RequestHeader("Authorization") String authorization) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Only managers can see all attendance
    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(token))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    // Extract manager ID from JWT
    Long menaxheriId = jwtUtil.extractId(token);

    return ResponseEntity.ok(
            prezencaService.getTeGjithaPrezencat(menaxheriId)
    );
}

// Monthly report of all workers for the current month (manager only)
@GetMapping("/raporti-mujor")
public ResponseEntity<?> getRaportiMujor(
        @RequestHeader("Authorization") String authorization) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(token))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    return ResponseEntity.ok(prezencaService.getRaportiMujor());
}

// Workers report for the current month: totals + each worker's days, projects, pay (manager only)
@GetMapping("/raporti-puntoreve")
public ResponseEntity<?> getRaportiPuntoreve(
        @RequestHeader("Authorization") String authorization) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(authorization.substring(7)))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    return ResponseEntity.ok(prezencaService.getRaportiPuntoreve());
}

@GetMapping("/puntori/{idPuntorit}")
public ResponseEntity<?> getPrezencatEPuntorit(
        @RequestHeader("Authorization") String authorization,
        @PathVariable Long idPuntorit) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);
    String role = jwtUtil.extractRole(token);
    Long idNgaTokeni = jwtUtil.extractId(token);

    // Managers see the worker's attendance on their own projects
    if ("ROLE_MENAXHER".equals(role)) {
        return ResponseEntity.ok(
                prezencaService.getPrezencatEPuntorit(idPuntorit, idNgaTokeni)
        );
    }

    // Workers can only see their own attendance
    if ("ROLE_PUNTOR".equals(role)) {
        if (!idPuntorit.equals(idNgaTokeni)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "Mund te shihni vetem prezencat tuaja"));
        }

        return ResponseEntity.ok(
                prezencaService.getPrezencatEPuntorit(idPuntorit, null)
        );
    }

    return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(Map.of("message", "Nuk keni qasje"));
}

@GetMapping("/nv")
public ResponseEntity<?> getPrezencatPaVerifikuara(
        @RequestHeader("Authorization") String authorization) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Only managers can see unverified attendance
    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(token))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    // Extract manager ID from JWT
    Long menaxheriId = jwtUtil.extractId(token);

    return ResponseEntity.ok(
            prezencaService.getPrezencatPaVerifikuara(menaxheriId)
    );
}

@PatchMapping("/v")
public ResponseEntity<?> verifikoPrezencat(
        @RequestHeader("Authorization") String authorization,
        @RequestBody VerifikoPrezenceRequest request) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Only managers can verify attendance
    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(token))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    // Extract manager ID from JWT
    Long menaxheriId = jwtUtil.extractId(token);

    prezencaService.verifikoPrezencat(request.idPrezencave(), menaxheriId);

    return ResponseEntity.noContent().build();
}

@PatchMapping("/c")
public ResponseEntity<?> anuloPrezencat(
        @RequestHeader("Authorization") String authorization,
        @RequestBody AnuloPrezenceRequest request) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Only managers can cancel attendance
    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(token))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    // Extract manager ID from JWT
    Long menaxheriId = jwtUtil.extractId(token);

    prezencaService.anuloPrezencat(
            request.idPrezencave(),
            request.arsyejaAnulimit(),
            menaxheriId
    );

    return ResponseEntity.noContent().build();
}

@PatchMapping("/{id}")
public ResponseEntity<?> perditesoPrezencen(
        @RequestHeader("Authorization") String authorization,
        @PathVariable Long id,
        @RequestBody PerditesoPrezenceRequest request) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Only managers can edit attendance
    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(token))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    // Extract manager ID from JWT
    Long menaxheriId = jwtUtil.extractId(token);

    prezencaService.perditesoPrezencen(id, request, menaxheriId);

    return ResponseEntity.noContent().build();
}

@DeleteMapping
public ResponseEntity<?> fshiPrezencen(
        @RequestHeader("Authorization") String authorization,
        @RequestBody(required = false) FshiPrezenceRequest request) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Managers delete the given attendance ids from their own projects
    if ("ROLE_MENAXHER".equals(jwtUtil.extractRole(token))) {
        Long menaxheriId = jwtUtil.extractId(token);

        prezencaService.fshiPrezencat(
                request == null ? null : request.idPrezencave(),
                menaxheriId
        );

        return ResponseEntity.noContent().build();
    }

    // Extract worker ID from JWT
    Long puntoriId = jwtUtil.extractId(token);

    // Delete today's attendance only if it is still not verified ("nv")
    prezencaService.fshiPrezencenESotme(puntoriId);

    return ResponseEntity.noContent().build();
}
}