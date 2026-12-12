package com.example.moler.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.exception.GlobalExceptionHandler;
import com.example.moler.model.Borxhi;
import com.example.moler.model.menaxheri;
import com.example.moler.model.puntori;
import com.example.moler.repository.BorxhiRepository;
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
import java.util.List;
import java.util.Optional;

/** /borxhet over HTTP: JSON -> service -> entity (repositories mocked). */
class BorxhiControllerTest {

    private final BorxhiRepository borxhiRepo = mock(BorxhiRepository.class);
    private final PuntoriRepository puntoriRepo = mock(PuntoriRepository.class);
    private final MenaxheriRepository menaxheriRepo = mock(MenaxheriRepository.class);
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
                .standaloneSetup(new BorxhiController(new BorxhiService(borxhiRepo, puntoriRepo, menaxheriRepo), jwtUtil))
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
            "{\"hiqDatenEKthimit\":true,\"dataEPlanifikuarEKthimit\":\"2027-02-01\"}"
    })
    void perditeso_invalid_400(String json) throws Exception {
        perditeso(json).andExpect(status().isBadRequest());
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
