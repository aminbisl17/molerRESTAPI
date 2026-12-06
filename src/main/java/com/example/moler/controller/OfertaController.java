package com.example.moler.controller;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.dto.Oferta.KrijoLinkunRequest;
import com.example.moler.dto.Oferta.KrijoOfertenRequest;
import com.example.moler.dto.Oferta.LinkuOfertesResponse;
import com.example.moler.dto.Oferta.NdryshoStatusinOfertesRequest;
import com.example.moler.dto.Oferta.OfertaResponse;
import com.example.moler.dto.Oferta.PerditesoOfertenRequest;
import com.example.moler.service.OfertaPdfService;
import com.example.moler.service.OfertaService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Access is restricted to MENAXHER in SecurityConfig ("/ofertat/**");
// every manager can see and edit the offers of every client
@RestController
@RequestMapping("/ofertat")
public class OfertaController {

    private final OfertaService ofertaService;
    private final OfertaPdfService ofertaPdfService;
    private final JwtUtil jwtUtil;

    public OfertaController(OfertaService ofertaService, OfertaPdfService ofertaPdfService, JwtUtil jwtUtil) {
        this.ofertaService = ofertaService;
        this.ofertaPdfService = ofertaPdfService;
        this.jwtUtil = jwtUtil;
    }

    // GET /ofertat/{id}/pdf — the same PDF the client downloads from the public link
    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {

        return PublicOfertaController.pdfResponse(ofertaPdfService.pdfPerMenaxher(id));
    }

    // POST /ofertat — the creating manager comes from the JWT
    @PostMapping
    public ResponseEntity<OfertaResponse> krijo(
            @RequestHeader("Authorization") String authorization,
            @RequestBody KrijoOfertenRequest request) {

        Long idMenaxherit = jwtUtil.extractId(authorization.substring(7));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ofertaService.krijo(idMenaxherit, request));
    }

    // GET /ofertat/klienti/{idKlientit} — newest first
    @GetMapping("/klienti/{idKlientit}")
    public ResponseEntity<List<OfertaResponse>> ofertatEKlientit(
            @PathVariable Long idKlientit) {

        return ResponseEntity.ok(ofertaService.ofertatEKlientit(idKlientit));
    }

    // GET /ofertat/projekti/{idProjektit} — all offers linked to a project, newest first
    @GetMapping("/projekti/{idProjektit}")
    public ResponseEntity<List<OfertaResponse>> ofertatEProjektit(
            @PathVariable Long idProjektit) {

        return ResponseEntity.ok(ofertaService.ofertatEProjektit(idProjektit));
    }

    // GET /ofertat/{id}
    @GetMapping("/{id}")
    public ResponseEntity<OfertaResponse> merr(@PathVariable Long id) {

        return ResponseEntity.ok(ofertaService.merr(id));
    }

    // PATCH /ofertat/{id}/statusi — {statusi, pershkrimiAnulimit?}
    @PatchMapping("/{id}/statusi")
    public ResponseEntity<OfertaResponse> ndryshoStatusin(
            @PathVariable Long id,
            @RequestBody NdryshoStatusinOfertesRequest request) {

        return ResponseEntity.ok(ofertaService.ndryshoStatusin(id, request));
    }

    // POST /ofertat/{id}/link — public link for the client; {rigjenero?: true} makes a new one
    @PostMapping("/{id}/link")
    public ResponseEntity<LinkuOfertesResponse> link(
            @PathVariable Long id,
            @RequestBody(required = false) KrijoLinkunRequest request) {

        return ResponseEntity.ok(ofertaService.krijoLinkun(id, request));
    }

    // PUT /ofertat/{id} — partial update, may also change the client's phone number
    @PutMapping("/{id}")
    public ResponseEntity<OfertaResponse> perditeso(
            @PathVariable Long id,
            @RequestBody PerditesoOfertenRequest request) {

        return ResponseEntity.ok(ofertaService.perditeso(id, request));
    }

    // DELETE /ofertat/{id} — any manager can delete any offer
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> fshi(@PathVariable Long id) {

        ofertaService.fshi(id);

        return ResponseEntity.noContent().build();
    }
}
