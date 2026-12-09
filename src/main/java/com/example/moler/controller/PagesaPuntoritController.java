package com.example.moler.controller;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.dto.Pagesa.PagesaResponse;
import com.example.moler.dto.Pagesa.PerditesoPagesenRequest;
import com.example.moler.dto.Pagesa.RegjistroPagesenRequest;
import com.example.moler.service.PagesaPuntoritService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Monthly worker payments. Access is restricted to MENAXHER in SecurityConfig ("/pagesat/**").
@RestController
@RequestMapping("/pagesat")
public class PagesaPuntoritController {

    private final PagesaPuntoritService pagesaService;
    private final JwtUtil jwtUtil;

    public PagesaPuntoritController(PagesaPuntoritService pagesaService, JwtUtil jwtUtil) {
        this.pagesaService = pagesaService;
        this.jwtUtil = jwtUtil;
    }

    // POST /pagesat — {idPuntorit, idMenaxherit?, pershkrimi?, muaji, pagesaBruto, tap?, kontributiPensionit?}
    // idMenaxherit missing -> the manager from the JWT
    @PostMapping
    public ResponseEntity<PagesaResponse> regjistro(
            @RequestHeader("Authorization") String authorization,
            @RequestBody RegjistroPagesenRequest request) {

        Long idMenaxherit = jwtUtil.extractId(authorization.substring(7));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pagesaService.regjistro(request, idMenaxherit));
    }

    // GET /pagesat/puntori/{idPuntorit} — newest month first
    @GetMapping("/puntori/{idPuntorit}")
    public ResponseEntity<List<PagesaResponse>> pagesatEPuntorit(@PathVariable Long idPuntorit) {
        return ResponseEntity.ok(pagesaService.pagesatEPuntorit(idPuntorit));
    }

    // PUT /pagesat/{id} — partial: pagesaBruto, tap, kontributiPensionit
    @PutMapping("/{id}")
    public ResponseEntity<PagesaResponse> perditeso(
            @PathVariable Long id,
            @RequestBody PerditesoPagesenRequest request) {
        return ResponseEntity.ok(pagesaService.perditeso(id, request));
    }

    // DELETE /pagesat/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> fshi(@PathVariable Long id) {
        pagesaService.fshi(id);
        return ResponseEntity.noContent().build();
    }
}
