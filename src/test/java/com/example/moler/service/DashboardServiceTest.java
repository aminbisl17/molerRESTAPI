package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.example.moler.repository.KerkesaRepository;
import com.example.moler.repository.KlientiRepository;
import com.example.moler.repository.PrezencaPuntoreveRepository;
import com.example.moler.repository.ProjektiDetajetRepository;
import com.example.moler.repository.ProjektiRepository;
import com.example.moler.repository.PuntoriRepository;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

class DashboardServiceTest {

    /** pasqyra is the amount paid (e_paguar) of projects completed this month, and VAT is based on it. */
    @Test
    void pasqyra_usesAmountPaid() {
        ProjektiDetajetRepository detajetRepo = mock(ProjektiDetajetRepository.class);
        TatimService tatimService = mock(TatimService.class);
        when(detajetRepo.sumEPaguarByProjektiStatusiAndPeriudha(eq("cm"), any(), any()))
                .thenReturn(new BigDecimal("150.5"));

        var r = new DashboardService(mock(PuntoriRepository.class), mock(ProjektiRepository.class),
                mock(PrezencaPuntoreveRepository.class), detajetRepo, mock(KlientiRepository.class),
                mock(KerkesaRepository.class), tatimService).getMenaxheriDashboard(1L);

        assertEquals(new BigDecimal("150.50"), r.pasqyra());
        verify(tatimService).llogaritTvsh(eq(new BigDecimal("150.50")), any());
    }
}
