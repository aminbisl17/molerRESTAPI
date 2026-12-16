package com.example.moler.service;

import com.example.moler.dto.Dashboard.MenaxheriDashboardResponse;
import com.example.moler.dto.Dashboard.PuntoriDashboardResponse;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.prezencapuntoreve;
import com.example.moler.repository.KerkesaRepository;
import com.example.moler.repository.KlientiRepository;
import com.example.moler.repository.PagesaPuntoritRepository;
import com.example.moler.repository.PrezencaPuntoreveRepository;
import com.example.moler.repository.ProjektiDetajetRepository;
import com.example.moler.repository.ProjektiRepository;
import com.example.moler.repository.PuntoriRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

@Service
public class DashboardService {

    private final PuntoriRepository puntoriRepository;
    private final ProjektiRepository projektiRepository;
    private final PrezencaPuntoreveRepository prezencaRepository;
    private final ProjektiDetajetRepository projektiDetajetRepository;
    private final KlientiRepository klientiRepository;
    private final KerkesaRepository kerkesaRepository;
    private final TatimService tatimService;
    private final PagesaPuntoritRepository pagesaRepository;

    public DashboardService(
            PuntoriRepository puntoriRepository,
            ProjektiRepository projektiRepository,
            PrezencaPuntoreveRepository prezencaRepository,
            ProjektiDetajetRepository projektiDetajetRepository,
            KlientiRepository klientiRepository,
            KerkesaRepository kerkesaRepository,
            TatimService tatimService,
            PagesaPuntoritRepository pagesaRepository
    ) {
        this.pagesaRepository = pagesaRepository;
        this.tatimService = tatimService;
        this.kerkesaRepository = kerkesaRepository;
        this.puntoriRepository = puntoriRepository;
        this.projektiRepository = projektiRepository;
        this.prezencaRepository = prezencaRepository;
        this.projektiDetajetRepository = projektiDetajetRepository;
        this.klientiRepository = klientiRepository;
    }

    @Transactional(readOnly = true)
    public MenaxheriDashboardResponse getMenaxheriDashboard(Long idMenaxherit) {

        if (idMenaxherit == null) {
            throw new IllegalArgumentException("Menaxheri eshte i detyrueshem");
        }

        long puntoretAktiv = puntoriRepository.countByStatusi("a");

        long paVerifikuara = prezencaRepository.countPaVerifikuaraByMenaxheriId(idMenaxherit);

        // "e" + "w" together, e.g. 2 + 3 = 5
        long projektetAktive = projektiRepository.countByStatusiIn(List.of("e", "w"));

        // Total e_paguar (amount paid, not the price) of projects completed ("cm") in the current month,
        // based on dita_perfundimit (set when the status changes to "cm")
        YearMonth muajiAktual = YearMonth.now(ZoneId.of("Europe/Skopje"));

        BigDecimal pasqyra = projektiDetajetRepository
                .sumEPaguarByProjektiStatusiAndPeriudha(
                        "cm",
                        muajiAktual.atDay(1).atStartOfDay(),
                        muajiAktual.plusMonths(1).atDay(1).atStartOfDay()
                )
                .setScale(2, RoundingMode.HALF_UP);

        // Total number of clients (tenant schema)
        long nrKlienteve = klientiRepository.count();

        // VAT on this month's total (rate valid on the first day of the month)
        var pasqyraTvsh = tatimService.llogaritTvsh(pasqyra, muajiAktual.atDay(1));

        return new MenaxheriDashboardResponse(
                puntoretAktiv, paVerifikuara, projektetAktive, pasqyra, nrKlienteve, pasqyraTvsh
        );
    }

    @Transactional(readOnly = true)
    public PuntoriDashboardResponse getPuntoriDashboard(Long idPuntorit) {

        if (!puntoriRepository.existsById(idPuntorit)) {
            throw new ResourceNotFoundException("Puntori nuk ekziston");
        }

        YearMonth muaji = YearMonth.now(ZoneId.of("Europe/Skopje"));
        LocalDate fillimi = muaji.atDay(1);
        LocalDate fundi = muaji.atEndOfMonth();

        List<prezencapuntoreve> teVerifikuara = prezencaRepository
                .findByPuntori_IdAndStatusiAndDitaBetween(idPuntorit, "v", fillimi, fundi);

        // Sum of each day's stored pay (pagesa_sot, set by the DB when the attendance was
        // recorded), not the worker's current daily wage: a wage change must not reprice old days
        BigDecimal rroga = teVerifikuara.stream()
                .map(p -> p.getPagesaSot() == null ? BigDecimal.ZERO : p.getPagesaSot())
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        // Days worked: full day 1, half day 0.5 (1 full + 1 half = 1.5)
        double ditet = teVerifikuara.stream()
                .mapToDouble(p -> "h".equals(p.getLlojiOrarit()) ? 0.5 : 1.0)
                .sum();

        // Own requests waiting for a decision
        long nrKerkesave = kerkesaRepository.countByPuntori_IdAndStatusi(idPuntorit, "w");

        // Pay after pension + TAP (rates valid on the first day of the month)
        PagaKalkulator kalkulator = tatimService.kalkulatorIPages(fillimi);
        var paga = kalkulator.llogarit(rroga);

        // What is still owed: earned minus already paid for this month. TAP is progressive, so
        // the net is the difference of the two nets, not the net of the difference.
        BigDecimal ePaguar = PagesaPuntoritService.totaliBruto(
                pagesaRepository.findByPuntori_IdAndMuajiOrderByIdDesc(idPuntorit, fillimi));
        BigDecimal mbeturNeto = paga.neto().subtract(kalkulator.llogarit(ePaguar).neto());

        return new PuntoriDashboardResponse(
                ditet, rroga, nrKerkesave, paga, ePaguar, rroga.subtract(ePaguar), mbeturNeto);
    }
}
