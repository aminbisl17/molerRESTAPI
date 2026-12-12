package com.example.moler.controller;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.moler.exception.GlobalExceptionHandler;
import com.example.moler.model.klienti;
import com.example.moler.model.projekti;
import com.example.moler.model.projektidetajet;
import com.example.moler.repository.KlientiRepository;
import com.example.moler.repository.ProjektiDetajetRepository;
import com.example.moler.repository.ProjektiRepository;
import com.example.moler.service.KlientiBorxhiService;
import com.example.moler.service.KlientiService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Client debts over HTTP (repositories mocked). */
class KlientiBorxhetTest {

    private final KlientiRepository klientiRepo = mock(KlientiRepository.class);
    private final ProjektiDetajetRepository detajetRepo = mock(ProjektiDetajetRepository.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        KlientiService klientiService = new KlientiService(klientiRepo, mock(ProjektiRepository.class));
        mvc = MockMvcBuilders
                .standaloneSetup(new KlientiController(
                        klientiService, new KlientiBorxhiService(detajetRepo, klientiService)))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static klienti klienti(Long id, String emri) {
        klienti k = new klienti();
        k.setId(id); k.setEmri(emri); k.setMbiemri("Gashi"); k.setNumriITelefonit("07" + id);
        return k;
    }

    private static projektidetajet projekti(Long id, klienti k, String pagesa, String ePaguar) {
        projekti p = new projekti();
        p.setId(id); p.setEmri("P" + id); p.setLokacioni("Tetove"); p.setStatusi("cm"); p.setKlienti(k);
        projektidetajet d = new projektidetajet();
        d.setProjekti(p);
        d.setPagesa(new BigDecimal(pagesa));
        d.setEPaguar(new BigDecimal(ePaguar));
        d.setDitaPerfundimit(LocalDateTime.of(2026, 12, 1, 10, 0));
        return d;
    }

    @Test
    void teGjitha_groupedByClient_largestDebtFirst() throws Exception {
        klienti a = klienti(1L, "Arta"), b = klienti(2L, "Blerim");
        when(detajetRepo.findMeBorxh()).thenReturn(List.of(
                projekti(10L, a, "500.00", "400.00"),
                projekti(11L, b, "1000.00", "0.00"),
                projekti(12L, a, "300.50", "100.25")));

        mvc.perform(get("/klienti/borxhet"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].idKlientit").value(2))
                .andExpect(jsonPath("$[0].borxhiTotal").value(1000.0))
                .andExpect(jsonPath("$[1].idKlientit").value(1))
                .andExpect(jsonPath("$[1].borxhiTotal").value(300.25))
                .andExpect(jsonPath("$[1].projektet.length()").value(2));
    }

    @Test
    void njeKlient_remainingPerProject() throws Exception {
        klienti a = klienti(1L, "Arta");
        when(klientiRepo.findById(1L)).thenReturn(Optional.of(a));
        when(detajetRepo.findMeBorxhByKlienti(1L)).thenReturn(List.of(projekti(10L, a, "500.00", "400.00")));

        mvc.perform(get("/klienti/1/borxhet"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emri").value("Arta"))
                .andExpect(jsonPath("$.borxhiTotal").value(100.0))
                .andExpect(jsonPath("$.projektet[0].idProjektit").value(10))
                .andExpect(jsonPath("$.projektet[0].dataPerfundimit").exists())
                .andExpect(jsonPath("$.projektet[0].pagesa").value(500.0))
                .andExpect(jsonPath("$.projektet[0].ePaguar").value(400.0))
                .andExpect(jsonPath("$.projektet[0].borxhi").value(100.0));
    }

    @Test
    void njeKlient_noDebt_zeroAndEmpty_missingClient_404() throws Exception {
        when(klientiRepo.findById(1L)).thenReturn(Optional.of(klienti(1L, "Arta")));

        mvc.perform(get("/klienti/1/borxhet"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.borxhiTotal").value(0.0))
                .andExpect(jsonPath("$.projektet").isEmpty());
        mvc.perform(get("/klienti/99/borxhet")).andExpect(status().isNotFound());
    }

    /** The rule itself is in the queries: only completed projects, and only with something left to pay. */
    @Test
    void queries_onlyCompletedAndNotFullyPaid() throws Exception {
        for (var m : List.of(
                ProjektiDetajetRepository.class.getMethod("findMeBorxh"),
                ProjektiDetajetRepository.class.getMethod("findMeBorxhByKlienti", Long.class))) {
            String jpql = m.getAnnotation(Query.class).value();
            assertTrue(jpql.contains("p.statusi = 'cm'"));
            assertTrue(jpql.contains("d.pagesa > d.ePaguar"));
        }
    }
}
