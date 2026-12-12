package com.example.moler.service;

import com.example.moler.dto.Klienti.KlientiBorxhiResponse;
import com.example.moler.dto.Klienti.KlientiBorxhiResponse.ProjektiBorxhi;
import com.example.moler.model.klienti;
import com.example.moler.model.projekti;
import com.example.moler.model.projektidetajet;
import com.example.moler.repository.ProjektiDetajetRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Client debts: pagesa - e_paguar of completed ("cm") projects. Calculated on every request,
 * so a debt disappears once ePaguar reaches pagesa. Worker debts are in BorxhiService.
 */
@Service
public class KlientiBorxhiService {

    private final ProjektiDetajetRepository projektiDetajetRepository;
    private final KlientiService klientiService;

    public KlientiBorxhiService(
            ProjektiDetajetRepository projektiDetajetRepository,
            KlientiService klientiService
    ) {
        this.projektiDetajetRepository = projektiDetajetRepository;
        this.klientiService = klientiService;
    }

    /** Only clients who owe something, largest debt first. */
    @Transactional(readOnly = true)
    public List<KlientiBorxhiResponse> teGjitha() {

        Map<Long, List<projektidetajet>> sipasKlientit = projektiDetajetRepository.findMeBorxh()
                .stream()
                .collect(Collectors.groupingBy(
                        d -> d.getProjekti().getKlienti().getId(),
                        LinkedHashMap::new,
                        Collectors.toList()));

        return sipasKlientit.values()
                .stream()
                .map(detajet -> toResponse(detajet.get(0).getProjekti().getKlienti(), detajet))
                .sorted(Comparator.comparing(KlientiBorxhiResponse::borxhiTotal).reversed())
                .toList();
    }

    /** One client; total 0.00 and no projects when nothing is owed. */
    @Transactional(readOnly = true)
    public KlientiBorxhiResponse borxhiIKlientit(Long idKlientit) {
        klienti k = klientiService.findKlienti(idKlientit);
        return toResponse(k, projektiDetajetRepository.findMeBorxhByKlienti(idKlientit));
    }

    private static KlientiBorxhiResponse toResponse(klienti k, List<projektidetajet> detajet) {

        List<ProjektiBorxhi> projektet = detajet.stream()
                .map(KlientiBorxhiService::toProjekti)
                .toList();

        BigDecimal total = projektet.stream()
                .map(ProjektiBorxhi::borxhi)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);

        return new KlientiBorxhiResponse(
                k.getId(),
                k.getEmri(),
                k.getMbiemri(),
                k.getNumriITelefonit(),
                total,
                projektet
        );
    }

    private static ProjektiBorxhi toProjekti(projektidetajet d) {
        projekti p = d.getProjekti();
        BigDecimal pagesa = d.getPagesa().setScale(2, RoundingMode.HALF_UP);
        BigDecimal ePaguar = d.getEPaguar().setScale(2, RoundingMode.HALF_UP);

        return new ProjektiBorxhi(
                p.getId(),
                p.getEmri(),
                p.getLokacioni(),
                d.getDitaPerfundimit() == null ? null : d.getDitaPerfundimit().toLocalDate(),
                pagesa,
                ePaguar,
                pagesa.subtract(ePaguar)
        );
    }
}
