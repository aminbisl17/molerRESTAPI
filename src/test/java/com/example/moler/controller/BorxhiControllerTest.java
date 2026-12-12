package com.example.moler.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.exception.GlobalExceptionHandler;
import com.example.moler.model.Borxhi;
import com.example.moler.model.Kerkesa;
import com.example.moler.model.menaxheri;
import com.example.moler.model.puntori;
import com.example.moler.repository.BorxhiRepository;
import com.example.moler.repository.KerkesaRepository;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.PuntoriRepository;
import com.example.moler.service.BorxhiService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** /borxhet over HTTP: JSON -> service -> entity (repositories mocked). */
class BorxhiControllerTest {

    private final BorxhiRepository borxhiRepo = mock(BorxhiRepository.class);
    private final PuntoriRepository puntoriRepo = mock(PuntoriRepository.class);
    private final MenaxheriRepository menaxheriRepo = mock(MenaxheriRepository.class);
    private final KerkesaRepository kerkesaRepo = mock(KerkesaRepository.class);
    private final JwtUtil jwtUtil = mock(JwtUtil.class);

    private final Borxhi ekzistues = new Borxhi();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        puntori p = new puntori();
        p.setId(7L); p.setEmri("Arben"); p.setMbiemri("Krasniqi");
        menaxheri m = new menaxheri();
        m.setId(5L); m.setEmri("Besa"); m.setMbiemri("Gashi");

        ekzistues.setPuntori(p);
        ekzistues.setMenaxheri(m);
        ekzistues.setShuma(new BigDecimal("200.00"));
        ekzistues.setMetodaEPageses("k");
        ekzistues.setDataEPlanifikuarEKthimit(LocalDate.of(2027, 1, 31));

        when(jwtUtil.extractId("t")).thenReturn(5L);
        when(puntoriRepo.findById(7L)).thenReturn(Optional.of(p));
        when(puntoriRepo.existsById(7L)).thenReturn(true);
        when(menaxheriRepo.findById(5L)).thenReturn(Optional.of(m));
        when(borxhiRepo.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        when(borxhiRepo.findWithPuntoriById(1L)).thenReturn(Optional.of(ekzistues));

        mvc = MockMvcBuilders
                .standaloneSetup(new BorxhiController(new BorxhiService(borxhiRepo, puntoriRepo, menaxheriRepo, kerkesaRepo), jwtUtil))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ResultActions krijo(String json) throws Exception {
        return mvc.perform(post("/borxhet").header("Authorization", "Bearer t")
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions perditeso(String json) throws Exception {
        return mvc.perform(put("/borxhet/1").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void krijo_managerFromToken() throws Exception {
        krijo("{\"idPuntorit\":7,\"shuma\":150.5,\"metodaEPageses\":\"k\",\"dataEPlanifikuarEKthimit\":\"2027-01-31\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idPuntorit").value(7))
                .andExpect(jsonPath("$.emri").value("Arben"))
                .andExpect(jsonPath("$.idMenaxherit").value(5))
                .andExpect(jsonPath("$.shuma").value(150.5))
                .andExpect(jsonPath("$.metodaEPageses").value("k"))
                .andExpect(jsonPath("$.dataEPlanifikuarEKthimit").value("2027-01-31"));
    }

    @Test
    void krijo_withoutReturnDate() throws Exception {
        krijo("{\"idPuntorit\":7,\"shuma\":10,\"metodaEPageses\":\"t\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataEPlanifikuarEKthimit").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"shuma\":10,\"metodaEPageses\":\"k\"}",                        // no worker
            "{\"idPuntorit\":7,\"metodaEPageses\":\"k\"}",                    // no amount
            "{\"idPuntorit\":7,\"shuma\":-1,\"metodaEPageses\":\"k\"}",
            "{\"idPuntorit\":7,\"shuma\":1.234,\"metodaEPageses\":\"k\"}",
            "{\"idPuntorit\":7,\"shuma\":10}",                                // no method
            "{\"idPuntorit\":7,\"shuma\":10,\"metodaEPageses\":\"x\"}"
    })
    void krijo_invalid_400(String json) throws Exception {
        krijo(json).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isNotEmpty());
        verify(borxhiRepo, never()).saveAndFlush(any());
    }

    @Test
    void krijo_unknownWorker_404() throws Exception {
        krijo("{\"idPuntorit\":99,\"shuma\":10,\"metodaEPageses\":\"k\"}").andExpect(status().isNotFound());
    }

    @Test
    void perditeso_onlySentFieldsChange() throws Exception {
        perditeso("{\"shuma\":50}").andExpect(status().isOk());

        assertEquals(new BigDecimal("50.00"), ekzistues.getShuma());
        assertEquals("k", ekzistues.getMetodaEPageses());
        assertEquals(LocalDate.of(2027, 1, 31), ekzistues.getDataEPlanifikuarEKthimit());
    }

    @Test
    void perditeso_removesReturnDate() throws Exception {
        perditeso("{\"hiqDatenEKthimit\":true}").andExpect(status().isOk());
        assertNull(ekzistues.getDataEPlanifikuarEKthimit());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"metodaEPageses\":\"\"}",
            "{\"statusi\":\"x\"}",
            "{\"statusi\":\"\"}",
            "{\"pershkrimiIAnulimit\":\"x\"}",                             // not cancelled
            "{\"hiqDatenEShtyrjes\":true,\"dataEShtyrjes\":\"2027-02-01\"}",
            "{\"hiqDatenEKthimit\":true,\"dataEPlanifikuarEKthimit\":\"2027-02-01\"}"
    })
    void perditeso_invalid_400(String json) throws Exception {
        perditeso(json).andExpect(status().isBadRequest());
    }

    @Test
    void krijo_startsWaitingAndUnpaid() throws Exception {
        krijo("{\"idPuntorit\":7,\"shuma\":10,\"metodaEPageses\":\"t\",\"pershkrimi\":\" avans \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paguar").value(0))
                .andExpect(jsonPath("$.statusi").value("w"))
                .andExpect(jsonPath("$.pershkrimi").value("avans"))
                .andExpect(jsonPath("$.dataEPerfundimit").isEmpty())
                .andExpect(jsonPath("$.dataEAnulimit").isEmpty());
    }

    @Test
    void perditeso_paguar_upToShuma() throws Exception {
        perditeso("{\"paguar\":200}").andExpect(status().isOk()).andExpect(jsonPath("$.paguar").value(200.0));
        perditeso("{\"paguar\":200.01}").andExpect(status().isBadRequest());
        perditeso("{\"paguar\":-0.01}").andExpect(status().isBadRequest());
        // shuma can't go below what is already repaid, unless both change
        perditeso("{\"shuma\":199}").andExpect(status().isBadRequest());
        assertEquals(new BigDecimal("200.00"), ekzistues.getShuma());
        perditeso("{\"shuma\":100,\"paguar\":50}").andExpect(status().isOk());
    }

    @Test
    void perditeso_statusi_fillsAndClearsDates() throws Exception {
        perditeso("{\"statusi\":\"p\"}").andExpect(status().isOk());
        LocalDateTime perfundimi = ekzistues.getDataEPerfundimit();
        assertNotNull(perfundimi);
        assertNull(ekzistues.getDataEAnulimit());

        // same status again: the original date stays
        perditeso("{\"statusi\":\"p\"}").andExpect(status().isOk());
        assertEquals(perfundimi, ekzistues.getDataEPerfundimit());

        perditeso("{\"statusi\":\"c\",\"pershkrimiIAnulimit\":\"gabim\"}").andExpect(status().isOk());
        assertNull(ekzistues.getDataEPerfundimit());
        assertNotNull(ekzistues.getDataEAnulimit());
        assertEquals("gabim", ekzistues.getPershkrimiIAnulimit());

        perditeso("{\"statusi\":\"w\"}").andExpect(status().isOk());
        assertNull(ekzistues.getDataEAnulimit());
        assertNull(ekzistues.getPershkrimiIAnulimit());
    }

    @Test
    void perditeso_shtyrja_canChangeEveryTime() throws Exception {
        perditeso("{\"statusi\":\"d\",\"dataEShtyrjes\":\"2027-02-01\",\"pershkrimiIShtyrjes\":\"semure\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusi").value("d"))
                .andExpect(jsonPath("$.dataEShtyrjes").value("2027-02-01"))
                .andExpect(jsonPath("$.pershkrimiIShtyrjes").value("semure"));
        perditeso("{\"dataEShtyrjes\":\"2027-03-01\"}").andExpect(status().isOk());
        assertEquals(LocalDate.of(2027, 3, 1), ekzistues.getDataEShtyrjes());
        perditeso("{\"hiqDatenEShtyrjes\":true,\"pershkrimiIShtyrjes\":\"\"}").andExpect(status().isOk());
        assertNull(ekzistues.getDataEShtyrjes());
        assertNull(ekzistues.getPershkrimiIShtyrjes());
    }

    private Kerkesa kerkesa(Long id, Long idPuntorit, String statusi) {
        puntori p = new puntori();
        p.setId(idPuntorit);
        Kerkesa k = mock(Kerkesa.class);
        when(k.getId()).thenReturn(id);
        when(k.getPuntori()).thenReturn(p);
        when(k.getStatusi()).thenReturn(statusi);
        when(k.getTitulli()).thenReturn("Avans");
        when(kerkesaRepo.findById(id)).thenReturn(Optional.of(k));
        return k;
    }

    private String meKerkese(long idKerkeses) {
        return "{\"idPuntorit\":7,\"shuma\":10,\"metodaEPageses\":\"k\",\"idKerkeses\":" + idKerkeses + "}";
    }

    @Test
    void krijo_withRequest() throws Exception {
        kerkesa(3L, 7L, "a");
        krijo(meKerkese(3)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.idKerkeses").value(3))
                .andExpect(jsonPath("$.titulliKerkeses").value("Avans"));
    }

    @Test
    void krijo_requestRules() throws Exception {
        kerkesa(3L, 8L, "a");   // another worker
        kerkesa(4L, 7L, "w");   // not approved yet
        kerkesa(5L, 7L, "a");   // already used
        when(borxhiRepo.existsByKerkesa_IdAndStatusiNot(5L, "c")).thenReturn(true);

        krijo(meKerkese(3)).andExpect(status().isBadRequest());
        krijo(meKerkese(4)).andExpect(status().isBadRequest());
        krijo(meKerkese(5)).andExpect(status().isConflict());
        krijo(meKerkese(99)).andExpect(status().isNotFound());
        verify(borxhiRepo, never()).saveAndFlush(any());
    }

    @Test
    void perditeso_addsAndRemovesRequest() throws Exception {
        kerkesa(3L, 7L, "a");
        perditeso("{\"idKerkeses\":3}").andExpect(status().isOk()).andExpect(jsonPath("$.idKerkeses").value(3));
        // other changes keep the link
        perditeso("{\"paguar\":1}").andExpect(status().isOk()).andExpect(jsonPath("$.idKerkeses").value(3));
        perditeso("{\"idKerkeses\":3,\"hiqKerkesen\":true}").andExpect(status().isBadRequest());
        perditeso("{\"hiqKerkesen\":true}").andExpect(status().isOk()).andExpect(jsonPath("$.idKerkeses").isEmpty());
    }

    /** A cancelled debt can't be reopened when its request already has a new debt. */
    @Test
    void perditeso_reopenCancelled_requestUsed_409() throws Exception {
        ekzistues.setKerkesa(kerkesa(3L, 7L, "a"));
        perditeso("{\"statusi\":\"c\"}").andExpect(status().isOk());
        when(borxhiRepo.existsByKerkesa_IdAndStatusiNotAndIdNot(3L, "c", 1L)).thenReturn(true);

        perditeso("{\"statusi\":\"w\"}").andExpect(status().isConflict());
        assertEquals("c", ekzistues.getStatusi());
        perditeso("{\"statusi\":\"w\",\"hiqKerkesen\":true}").andExpect(status().isOk());
    }

    @Test
    void lists_andDelete() throws Exception {
        when(borxhiRepo.findAllByOrderByDataEAprovimitDescIdDesc()).thenReturn(List.of(ekzistues));
        when(borxhiRepo.findByPuntori_IdOrderByDataEAprovimitDescIdDesc(7L)).thenReturn(List.of(ekzistues));

        mvc.perform(get("/borxhet")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/borxhet/puntori/7")).andExpect(status().isOk()).andExpect(jsonPath("$[0].shuma").value(200));
        mvc.perform(get("/borxhet/puntori/99")).andExpect(status().isNotFound());
        mvc.perform(get("/borxhet/99")).andExpect(status().isNotFound());

        mvc.perform(delete("/borxhet/1")).andExpect(status().isNoContent());
        verify(borxhiRepo).delete(ekzistues);
    }

    /** A worker or manager may have been left out in the DB (both columns are nullable). */
    @Test
    void nje_withoutWorkerAndManager() throws Exception {
        Borxhi b = new Borxhi();
        b.setMetodaEPageses("t");
        when(borxhiRepo.findWithPuntoriById(2L)).thenReturn(Optional.of(b));

        mvc.perform(get("/borxhet/2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.idPuntorit").isEmpty())
                .andExpect(jsonPath("$.idMenaxherit").isEmpty());
    }
}
