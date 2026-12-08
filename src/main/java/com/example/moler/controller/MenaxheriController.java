package com.example.moler.controller;

import com.example.moler.dto.MenaxheriDTO.MenaxheriResponseDTO;
import com.example.moler.authentication.JwtUtil;
import com.example.moler.dto.MenaxheriDTO.RegisterMenaxheri;
import com.example.moler.model.menaxheri;
import com.example.moler.model.puntori;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.PuntoriRepository;
import com.example.moler.service.DashboardService;
import com.example.moler.service.RaportiFinanciarService;
import com.example.moler.service.NotificationService;
import com.example.moler.dto.Notification.Marresi;
import com.example.moler.dto.MenaxheriDTO.UpdateMenaxheriDTO;
import com.example.moler.dto.MenaxheriDTO.UpdatePuntoriDTO;
import com.example.moler.dto.PuntoriDTO.PuntoriResponseDTO;
import com.example.moler.dto.PuntoriDTO.RegisterPuntoriDTO;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/menaxheri")
public class MenaxheriController {

    private final MenaxheriRepository menaxheriRepository;

    private final JwtUtil jwtUtil;

    private final PuntoriRepository puntoriRepository;

    private final DashboardService dashboardService;

    private final NotificationService notificationService;

    private final RaportiFinanciarService raportiFinanciarService;


    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

public MenaxheriController(
        MenaxheriRepository menaxheriRepository,
        PuntoriRepository puntoriRepository,
        JwtUtil jwtUtil,
        DashboardService dashboardService,
        NotificationService notificationService,
        RaportiFinanciarService raportiFinanciarService) {

    this.raportiFinanciarService = raportiFinanciarService;

    this.notificationService = notificationService;
    this.menaxheriRepository = menaxheriRepository;
    this.puntoriRepository = puntoriRepository;
    this.jwtUtil = jwtUtil;
    this.dashboardService = dashboardService;
}

// --------------------------------------------------
// MENAXHERI DASHBOARD
// GET /menaxheri/dashboard
// --------------------------------------------------

@GetMapping("/dashboard")
public ResponseEntity<?> getDashboard(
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

    // Extract manager ID from JWT
    Long menaxheriId = jwtUtil.extractId(token);

    return ResponseEntity.ok(
            dashboardService.getMenaxheriDashboard(menaxheriId)
    );
}

// --------------------------------------------------
// FINANCIAL REPORT (completed projects)
// GET /menaxheri/raporti-financiar?nga=YYYY-MM-DD&deri=YYYY-MM-DD (both optional)
// --------------------------------------------------

@GetMapping("/raporti-financiar")
public ResponseEntity<?> getRaportiFinanciar(
        @RequestHeader("Authorization") String authorization,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate nga,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deri) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(authorization.substring(7)))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    return ResponseEntity.ok(raportiFinanciarService.raporti(nga, deri));
}

    // --------------------------------------------------
    // REGISTER MENAXHERI
    // --------------------------------------------------

    // Only the company account can add managers: SecurityConfig requires
    // ROLE_COMPANY, which JwtAuthFilter grants to a company token
    // (from /auth/company/login) whose company owns the tenant in X-Tenant-ID.
    @PostMapping("/register")
    public ResponseEntity<?> registerMenaxheri(
            @RequestBody RegisterMenaxheri dto) {

        // Validate required fields
        if (dto.emri() == null || dto.emri().isBlank()
                || dto.mbiemri() == null || dto.mbiemri().isBlank()
                || dto.numriTelefonit() == null || dto.numriTelefonit().isBlank()
                || dto.username() == null || dto.username().isBlank()
                || dto.password() == null || dto.password().isBlank()) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Required fields are missing"));
        }

        // Check existing username
        if (menaxheriRepository.existsByUsername(dto.username())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Username already exists"));
        }

        // Check existing phone number
        if (menaxheriRepository.existsByNumriTelefonit(
                dto.numriTelefonit())) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Phone number already exists"));
        }

        // Create manager
        menaxheri menaxheri = new menaxheri();

        menaxheri.setEmri(dto.emri());
        menaxheri.setMbiemri(dto.mbiemri());
        menaxheri.setNumriTelefonit(dto.numriTelefonit());
        menaxheri.setEmail(dto.email());
        menaxheri.setUsername(dto.username());

        // BCrypt password hashing
        menaxheri.setPassword(
                passwordEncoder.encode(dto.password())
        );

        menaxheriRepository.save(menaxheri);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", "Menaxheri registered successfully",
                        "username", menaxheri.getUsername()
                ));
    }

    // --------------------------------------------------
// GET LOGGED-IN MENAXHERI
// --------------------------------------------------

@GetMapping("/data")
public ResponseEntity<?> getMyProfile(
        @RequestHeader("Authorization") String authorization) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Extract manager ID from JWT
    Long menaxheriId = jwtUtil.extractId(token);

    // Find manager using token ID
    menaxheri menaxheri = menaxheriRepository.findById(menaxheriId)
            .orElse(null);

    if (menaxheri == null) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", "Menaxheri not found"));
    }

    MenaxheriResponseDTO response = new MenaxheriResponseDTO(
            menaxheri.getId(),
            menaxheri.getEmri(),
            menaxheri.getMbiemri(),
            menaxheri.getNumriTelefonit(),
            menaxheri.getEmail(),
            menaxheri.getUsername()
    );

    return ResponseEntity.ok(response);
}

// --------------------------------------------------
// UPDATE LOGGED-IN MENAXHERI
// --------------------------------------------------

@PutMapping("/update")
public ResponseEntity<?> updateMyProfile(
        @RequestHeader("Authorization") String authorization,
        @RequestBody UpdateMenaxheriDTO dto) {

    if (authorization == null || !authorization.startsWith("Bearer ")) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Access token is missing"));
    }

    String token = authorization.substring(7);

    // Only managers can update a manager profile; the ID alone is not enough,
    // because a worker can have the same ID as a manager
    if (!"ROLE_MENAXHER".equals(jwtUtil.extractRole(token))) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Nevoitet qasja e menaxherit"));
    }

    Long menaxheriId = jwtUtil.extractId(token);

    menaxheri menaxheri = menaxheriRepository.findById(menaxheriId)
            .orElse(null);

    if (menaxheri == null) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", "Menaxheri not found"));
    }

    // Update personal information
    if (dto.emri() != null && !dto.emri().isBlank()) {
        menaxheri.setEmri(dto.emri());
    }

    if (dto.mbiemri() != null && !dto.mbiemri().isBlank()) {
        menaxheri.setMbiemri(dto.mbiemri());
    }

    if (dto.numriTelefonit() != null && !dto.numriTelefonit().isBlank()) {

        if (!dto.numriTelefonit().equals(menaxheri.getNumriTelefonit())
                && menaxheriRepository.existsByNumriTelefonit(dto.numriTelefonit())) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Phone number already exists"));
        }

        menaxheri.setNumriTelefonit(dto.numriTelefonit());
    }

    if (dto.email() != null && !dto.email().isBlank()) {
        menaxheri.setEmail(dto.email());
    }

    if (dto.username() != null && !dto.username().isBlank()) {

        if (!dto.username().equals(menaxheri.getUsername())
                && menaxheriRepository.existsByUsername(dto.username())) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Username already exists"));
        }

        menaxheri.setUsername(dto.username());
    }

    // Update password using BCrypt
    if (dto.password() != null && !dto.password().isBlank()) {

        if (dto.password().length() < 8) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Password must contain at least 8 characters"));
        }

        menaxheri.setPassword(passwordEncoder.encode(dto.password()));
    }

    menaxheriRepository.save(menaxheri);

    MenaxheriResponseDTO response = new MenaxheriResponseDTO(
            menaxheri.getId(),
            menaxheri.getEmri(),
            menaxheri.getMbiemri(),
            menaxheri.getNumriTelefonit(),
            menaxheri.getEmail(),
            menaxheri.getUsername()
    );

    return ResponseEntity.ok(response);
}

// --------------------------------------------------
// REGISTER PUNTORI
// --------------------------------------------------

@PostMapping("/puntori/register")
public ResponseEntity<?> registerPuntori(
        @RequestBody RegisterPuntoriDTO dto) {

    // Validate required fields
    if (dto.emri() == null || dto.emri().isBlank()
            || dto.mbiemri() == null || dto.mbiemri().isBlank()
            || dto.numriTelefonit() == null || dto.numriTelefonit().isBlank()
            || dto.username() == null || dto.username().isBlank()
            || dto.password() == null || dto.password().isBlank()
            || dto.pozita() == null || dto.pozita().isBlank()
            || dto.rrogaDitore() == null) {

        return ResponseEntity.badRequest()
                .body(Map.of("message", "Required fields are missing"));
    }

    // Validate password length
    if (dto.password().length() < 8) {
        return ResponseEntity.badRequest()
                .body(Map.of("message", "Password must contain at least 8 characters"));
    }

    // Validate position: p, nm, m
    String pozita = dto.pozita().trim().toLowerCase();

    if (!java.util.Set.of("p", "nm", "m").contains(pozita)) {
        return ResponseEntity.badRequest()
                .body(Map.of("message", "Pozita must be p, nm, or m"));
    }

    // Validate daily salary
    if (dto.rrogaDitore().signum() < 0) {
        return ResponseEntity.badRequest()
                .body(Map.of("message", "Daily salary cannot be negative"));
    }

    // Check existing username
    if (puntoriRepository.existsByUsername(dto.username())) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "Username already exists"));
    }

    // Check existing phone number
    if (puntoriRepository.existsByNumriTelefonit(dto.numriTelefonit())) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "Phone number already exists"));
    }

    // Create employee
    puntori puntori = new puntori();

    puntori.setEmri(dto.emri().trim());
    puntori.setMbiemri(dto.mbiemri().trim());
    puntori.setNumriTelefonit(dto.numriTelefonit().trim());
    puntori.setUsername(dto.username().trim());

    // Hash password
    puntori.setPassword(passwordEncoder.encode(dto.password()));

    // Employee position and salary
    puntori.setPozita(pozita);
    puntori.setRrogaDitore(dto.rrogaDitore());

    // Default status
    puntori.setStatusi("a");

    // Save employee
    puntori savedPuntori = puntoriRepository.save(puntori);

    // Return response DTO
    PuntoriResponseDTO response = new PuntoriResponseDTO(
            savedPuntori.getId(),
            savedPuntori.getEmri(),
            savedPuntori.getMbiemri(),
            savedPuntori.getNumriTelefonit(),
            savedPuntori.getUsername(),
            savedPuntori.getPozita(),
            savedPuntori.getRrogaDitore(),
            savedPuntori.getStatusi(),
            savedPuntori.getDataKrijimit(),
            savedPuntori.getDataEDeaktivizimit()
    );

    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}

// PUT /menaxheri/puntori/{id}
@PutMapping("/puntori/{id}")
public ResponseEntity<?> updatePuntori(
        @PathVariable Long id,
        @RequestBody UpdatePuntoriDTO dto) {

    puntori puntori = puntoriRepository.findById(id).orElse(null);

    if (puntori == null) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", "Puntori not found"));
    }

    // Old values, to tell the worker what changed
    String paraPozita = puntori.getPozita();
    BigDecimal paraRroga = puntori.getRrogaDitore();
    List<Object> paraTjera = List.of(
            Objects.toString(puntori.getEmri(), ""),
            Objects.toString(puntori.getMbiemri(), ""),
            Objects.toString(puntori.getNumriTelefonit(), ""),
            Objects.toString(puntori.getStatusi(), "")
    );

    // Validate position
    if (dto.pozita() != null && !dto.pozita().isBlank()) {
        String pozita = dto.pozita().trim().toLowerCase();

        if (!java.util.Set.of("p", "nm", "m").contains(pozita)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Pozita must be p, nm, or m"));
        }

        puntori.setPozita(pozita);
    }

    // Validate status
    if (dto.statusi() != null && !dto.statusi().isBlank()) {
        String statusi = dto.statusi().trim().toLowerCase();

        if (!java.util.Set.of("a", "ja").contains(statusi)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Statusi must be a (aktiv) or ja (jo aktiv)"));
        }

        puntori.setStatusi(statusi);
    }

    // Update ordinary fields
    if (dto.emri() != null && !dto.emri().isBlank()) {
        puntori.setEmri(dto.emri().trim());
    }

    if (dto.mbiemri() != null && !dto.mbiemri().isBlank()) {
        puntori.setMbiemri(dto.mbiemri().trim());
    }

    if (dto.numriTelefonit() != null && !dto.numriTelefonit().isBlank()) {

        String phone = dto.numriTelefonit().trim();

        if (puntoriRepository.existsByNumriTelefonitAndIdNot(phone, id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Phone number already exists"));
        }

        puntori.setNumriTelefonit(phone);
    }


    if (dto.rrogaDitore() != null) {
        if (dto.rrogaDitore().signum() < 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Daily salary cannot be negative"));
        }

        puntori.setRrogaDitore(dto.rrogaDitore());
    }

    puntori updated = puntoriRepository.save(puntori);

    njoftoPuntorinPerNdryshimet(updated, paraPozita, paraRroga, paraTjera);

    PuntoriResponseDTO response = new PuntoriResponseDTO(
            updated.getId(),
            updated.getEmri(),
            updated.getMbiemri(),
            updated.getNumriTelefonit(),
            updated.getUsername(),
            updated.getPozita(),
            updated.getRrogaDitore(),
            updated.getStatusi(),
            updated.getDataKrijimit(),
            updated.getDataEDeaktivizimit()
    );

    return ResponseEntity.ok(response);
}
// Display names for puntori.pozita in notifications; an unknown code is shown as-is.
private static final Map<String, String> EMRAT_E_POZITAVE = Map.of(
        "p", "Puntor",
        "nm", "Ndihmes Mjeshter",
        "m", "Mjeshter"
);

// Notifies the worker about a manager's changes: one notification, one sentence per change.
// Daily wage and position get their own sentence; any other change gets a generic one.
// Nothing is sent if nothing actually changed. A notification failure never fails the update.
private void njoftoPuntorinPerNdryshimet(
        puntori p,
        String paraPozita,
        BigDecimal paraRroga,
        List<Object> paraTjera) {

    List<String> fjalite = new ArrayList<>();

    boolean rrogaNdryshoi = p.getRrogaDitore() != null
            && (paraRroga == null || paraRroga.compareTo(p.getRrogaDitore()) != 0);
    if (rrogaNdryshoi) {
        fjalite.add("Rroga juaj ditore tani eshte "
                + p.getRrogaDitore().setScale(2, RoundingMode.HALF_UP) + " €.");
    }

    if (p.getPozita() != null && !p.getPozita().equals(paraPozita)) {
        fjalite.add("Pozita juaj tani eshte "
                + EMRAT_E_POZITAVE.getOrDefault(p.getPozita(), p.getPozita()) + ".");
    }

    List<Object> tani = List.of(
            Objects.toString(p.getEmri(), ""),
            Objects.toString(p.getMbiemri(), ""),
            Objects.toString(p.getNumriTelefonit(), ""),
            Objects.toString(p.getStatusi(), "")
    );
    if (!tani.equals(paraTjera)) {
        fjalite.add("Te dhenat tuaja u perditesuan nga menaxheri.");
    }

    if (fjalite.isEmpty()) {
        return;
    }

    String titulli = fjalite.size() == 1 && rrogaNdryshoi ? "Rroga u perditesua"
            : fjalite.size() == 1 && fjalite.get(0).startsWith("Pozita") ? "Pozita u perditesua"
            : "Te dhenat u perditesuan";

    try {
        notificationService.dergo(
                List.of(Marresi.puntor(p.getId())),
                titulli,
                String.join(" ", fjalite),
                Map.of("tipi", "puntori_perditesuar", "idPuntorit", p.getId())
        );
    } catch (Exception e) {
        // the update is already saved; don't fail the request because of the notification
    }
}

// DELETE /menaxheri/puntori/{id}
@DeleteMapping("/puntori/{id}")
public ResponseEntity<?> deletePuntori(@PathVariable Long id) {

    puntori puntori = puntoriRepository.findById(id).orElse(null);

    if (puntori == null) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", "Puntori not found"));
    }

    puntoriRepository.delete(puntori);

    return ResponseEntity.ok(
            Map.of("message", "Puntori deleted successfully")
    );
}
// GET /menaxheri/puntori
@GetMapping("/puntori")
public ResponseEntity<?> getAllPuntori() {

    List<puntori> puntoret = puntoriRepository.findAll();

    List<PuntoriResponseDTO> response = puntoret.stream()
            .map(puntori -> new PuntoriResponseDTO(
                    puntori.getId(),
                    puntori.getEmri(),
                    puntori.getMbiemri(),
                    puntori.getNumriTelefonit(),
                    puntori.getUsername(),
                    puntori.getPozita(),
                    puntori.getRrogaDitore(),
                    puntori.getStatusi(),
                    puntori.getDataKrijimit(),
                    puntori.getDataEDeaktivizimit()
            ))
            .toList();

    return ResponseEntity.ok(response);
}
}
