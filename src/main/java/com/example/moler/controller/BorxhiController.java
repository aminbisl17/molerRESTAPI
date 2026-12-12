package com.example.moler.controller;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.dto.Borxhi.BorxhiResponse;
import com.example.moler.dto.Borxhi.PerditesoBorxhinRequest;
import com.example.moler.dto.Borxhi.RegjistroBorxhinRequest;
import com.example.moler.service.BorxhiService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Worker debts. Access is restricted to MENAXHER in SecurityConfig ("/borxhet/**").
@RestController
@RequestMapping("/borxhet")
public class BorxhiController {

    private final BorxhiService borxhiService;
    private final JwtUtil jwtUtil;

    public BorxhiController(BorxhiService borxhiService, JwtUtil jwtUtil) {
        this.borxhiService = borxhiService;
        this.jwtUtil = jwtUtil;
    }

    // POST /borxhet — {idPuntorit, shuma, metodaEPageses, dataEPlanifikuarEKthimit?, pershkrimi?, idKerkeses?}; manager from the JWT
    @PostMapping
    public ResponseEntity<BorxhiResponse> regjistro(
            @RequestHeader("Authorization") String authorization,
            @RequestBody RegjistroBorxhinRequest request) {

        Long idMenaxherit = jwtUtil.extractId(authorization.substring(7));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(borxhiService.regjistro(request, idMenaxherit));
    }

    // GET /borxhet — all debts, newest first
    @GetMapping
    public ResponseEntity<List<BorxhiResponse>> teGjitha() {
        return ResponseEntity.ok(borxhiService.teGjitha());
    }

    // GET /borxhet/puntori/{idPuntorit} — one worker's debts, newest first
    @GetMapping("/puntori/{idPuntorit}")
    public ResponseEntity<List<BorxhiResponse>> borxhetEPuntorit(@PathVariable Long idPuntorit) {
        return ResponseEntity.ok(borxhiService.borxhetEPuntorit(idPuntorit));
    }

    // GET /borxhet/{id}
    @GetMapping("/{id}")
    public ResponseEntity<BorxhiResponse> nje(@PathVariable Long id) {
        return ResponseEntity.ok(borxhiService.nje(id));
    }

    // PUT /borxhet/{id} — partial: shuma, metodaEPageses, dataEPlanifikuarEKthimit / hiqDatenEKthimit,
    // paguar, statusi, pershkrimi, dataEShtyrjes / hiqDatenEShtyrjes, pershkrimiIShtyrjes, pershkrimiIAnulimit,
    // idKerkeses / hiqKerkesen
    @PutMapping("/{id}")
    public ResponseEntity<BorxhiResponse> perditeso(
            @PathVariable Long id,
            @RequestBody PerditesoBorxhinRequest request) {
        return ResponseEntity.ok(borxhiService.perditeso(id, request));
    }

    // DELETE /borxhet/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> fshi(@PathVariable Long id) {
        borxhiService.fshi(id);
        return ResponseEntity.noContent().build();
    }
}
