package com.example.moler.controller;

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

    public PagesaPuntoritController(PagesaPuntoritService pagesaService) {
        this.pagesaService = pagesaService;
    }

    // POST /pagesat — {idPuntorit, muaji, pagesaBruto, tap?, kontributiPensionit?}
    @PostMapping
    public ResponseEntity<PagesaResponse> regjistro(@RequestBody RegjistroPagesenRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pagesaService.regjistro(request));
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
