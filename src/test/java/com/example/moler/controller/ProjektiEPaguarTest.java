package com.example.moler.controller;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.exception.GlobalExceptionHandler;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;
import com.example.moler.model.projekti;
import com.example.moler.model.projektidetajet;
import com.example.moler.repository.MaterialiRepository;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.ProjektiDetajetRepository;
import com.example.moler.repository.ProjektiMaterialiRepository;
import com.example.moler.repository.ProjektiPrezencaMenaxheretRepository;
import com.example.moler.repository.ProjektiPrezencaPuntoretRepository;
import com.example.moler.repository.ProjektiRepository;
import com.example.moler.repository.PuntoriRepository;
import com.example.moler.service.KlientiService;
import com.example.moler.service.OfertaService;
import com.example.moler.service.ProjektiService;
import com.example.moler.service.TatimService;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** projekti_detajet.e_paguar over HTTP: JSON -> validation -> service -> entity (repositories mocked). */
class ProjektiEPaguarTest {

    private final ProjektiRepository projektiRepo = mock(ProjektiRepository.class);
    private final MenaxheriRepository menaxheriRepo = mock(MenaxheriRepository.class);
    private final ProjektiDetajetRepository detajetRepo = mock(ProjektiDetajetRepository.class);
    private final KlientiService klientiService = mock(KlientiService.class);
    private final JwtUtil jwtUtil = mock(JwtUtil.class);

    private final projektidetajet ekzistues = new projektidetajet();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ProjektiService service = new ProjektiService(
                projektiRepo, menaxheriRepo, mock(PuntoriRepository.class), mock(MaterialiRepository.class),
                mock(ProjektiMaterialiRepository.class), mock(ProjektiPrezencaMenaxheretRepository.class),
                mock(ProjektiPrezencaPuntoretRepository.class), detajetRepo, klientiService,
                mock(TatimService.class), mock(OfertaService.class));
        ReflectionTestUtils.setField(service, "entityManager", mock(EntityManager.class));

        klienti k = new klienti();
        k.setId(7L);
        projekti p = new projekti();
        p.setId(1L);
        p.setStatusi("w");
        p.setKlienti(k);
        ekzistues.setProjekti(p);
        ekzistues.setM2(new BigDecimal("80.00"));
        ekzistues.setPagesa(new BigDecimal("1000.00"));

        when(jwtUtil.extractId("t")).thenReturn(5L);
        when(menaxheriRepo.findById(5L)).thenReturn(Optional.of(new menaxheri()));
        when(klientiService.findKlienti(7L)).thenReturn(k);
        when(projektiRepo.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        when(projektiRepo.findById(1L)).thenReturn(Optional.of(p));
        when(detajetRepo.findByProjektiId(1L)).thenReturn(Optional.of(ekzistues));

        mvc = MockMvcBuilders.standaloneSetup(new ProjektiController(service, jwtUtil))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ResultActions krijo(String ePaguar) throws Exception {
        return mvc.perform(post("/projekti/create")
                .header("Authorization", "Bearer t")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"emri\":\"P\",\"idKlientit\":7,\"detajet\":{\"m2\":80,\"pagesa\":1000" + ePaguar + "}}"));
    }

    private ResultActions perditeso(String detajet) throws Exception {
        return mvc.perform(put("/projekti/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"detajet\":{" + detajet + "}}"));
    }

    private BigDecimal ruajtur() {
        ArgumentCaptor<projektidetajet> captor = ArgumentCaptor.forClass(projektidetajet.class);
        verify(detajetRepo).save(captor.capture());
        return captor.getValue().getEPaguar();
    }

    private static void assertShuma(String pritur, BigDecimal aktuale) {
        assertNotNull(aktuale);
        assertEquals(0, new BigDecimal(pritur).compareTo(aktuale), "was " + aktuale);
    }

    @Test
    void entitetiIRi_eshteZero() {
        assertShuma("0.00", new projektidetajet().getEPaguar());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ",\"ePaguar\":null"})
    void krijo_paVlere_ruanZero(String ePaguar) throws Exception {
        krijo(ePaguar).andExpect(status().isCreated());
        assertShuma("0.00", ruajtur());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "150.75", "9999999999.99"})
    void vleraTeVlefshme_ruhen(String vlera) throws Exception {
        krijo(",\"ePaguar\":" + vlera).andExpect(status().isCreated());
        assertShuma(vlera, ruajtur());

        perditeso("\"ePaguar\":" + vlera).andExpect(status().isOk());
        assertShuma(vlera, ekzistues.getEPaguar());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "-5", "10.123", "10000000000"})
    void vleraTePavlefshme_400(String vlera) throws Exception {
        for (ResultActions r : List.of(krijo(",\"ePaguar\":" + vlera), perditeso("\"ePaguar\":" + vlera))) {
            r.andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value(containsString("Shuma e paguar")));
        }
        verify(detajetRepo, never()).save(any());
    }

    @Test
    void perditeso_paVlere_nukNdryshon() throws Exception {
        ekzistues.setEPaguar(new BigDecimal("150.75"));

        perditeso("\"pagesa\":1200").andExpect(status().isOk());

        assertShuma("1200", ekzistues.getPagesa());
        assertShuma("150.75", ekzistues.getEPaguar());
    }

    @Test
    void detajet_kthejneEPaguar() throws Exception {
        ekzistues.setEPaguar(new BigDecimal("150.75"));

        mvc.perform(get("/projekti/1").header("Authorization", "Bearer t"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detajet.ePaguar").value(150.75));
    }
}
