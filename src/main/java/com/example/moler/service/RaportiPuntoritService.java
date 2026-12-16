package com.example.moler.service;

import com.example.moler.dto.Raporti.PuntoriRaportiResponse;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Borxhi;
import com.example.moler.model.PagesaPuntorit;
import com.example.moler.model.menaxheri;
import com.example.moler.model.prezencapuntoreve;
import com.example.moler.repository.BorxhiRepository;
import com.example.moler.repository.PagesaPuntoritRepository;
import com.example.moler.repository.PrezencaPuntoreveRepository;
import com.example.moler.repository.PuntoriRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

/** The worker's own monthly report (GET /puntori/raportet). Read only. */
@Service
public class RaportiPuntoritService {

    private static final ZoneId ZONA = ZoneId.of("Europe/Skopje");

    private final PuntoriRepository puntoriRepository;
    private final PrezencaPuntoreveRepository prezencaRepository;
    private final PagesaPuntoritRepository pagesaRepository;
    private final BorxhiRepository borxhiRepository;

    public RaportiPuntoritService(
            PuntoriRepository puntoriRepository,
            PrezencaPuntoreveRepository prezencaRepository,
            PagesaPuntoritRepository pagesaRepository,
            BorxhiRepository borxhiRepository
    ) {
        this.puntoriRepository = puntoriRepository;
        this.prezencaRepository = prezencaRepository;
        this.pagesaRepository = pagesaRepository;
        this.borxhiRepository = borxhiRepository;
    }

    /** muaji / viti null = current month (Europe/Skopje). */
    @Transactional(readOnly = true)
    public PuntoriRaportiResponse raporti(Long idPuntorit, Integer muaji, Integer viti) {

        if (idPuntorit == null || !puntoriRepository.existsById(idPuntorit)) {
            throw new ResourceNotFoundException("Puntori nuk ekziston");
        }

        YearMonth tani = YearMonth.now(ZONA);
        int m = muaji == null ? tani.getMonthValue() : muaji;
        int v = viti == null ? tani.getYear() : viti;

        if (m < 1 || m > 12) {
            throw new IllegalArgumentException("Muaji duhet te jete nga 1 deri 12");
        }
        if (v < 2000 || v > 2100) {
            throw new IllegalArgumentException("Viti nuk eshte valid");
        }

        YearMonth ym = YearMonth.of(v, m);
        LocalDate fillimi = ym.atDay(1);

        // Verified days: full day 1, half day 0.5; pay = stored pagesa_sot of each day
        List<prezencapuntoreve> ditet = prezencaRepository
                .findByPuntori_IdAndStatusiAndDitaBetween(idPuntorit, "v", fillimi, ym.atEndOfMonth());

        double ditetEPunes = ditet.stream()
                .mapToDouble(p -> "h".equals(p.getLlojiOrarit()) ? 0.5 : 1.0)
                .sum();

        BigDecimal paga = ditet.stream()
                .map(p -> p.getPagesaSot() == null ? BigDecimal.ZERO : p.getPagesaSot())
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        List<PagesaPuntorit> pagesatEMuajit =
                pagesaRepository.findByPuntori_IdAndMuajiOrderByIdDesc(idPuntorit, fillimi);
        BigDecimal ePaguar = PagesaPuntoritService.totaliBruto(pagesatEMuajit);

        List<PuntoriRaportiResponse.Pagesa> pagesat = pagesatEMuajit.stream()
                .map(RaportiPuntoritService::pagesa)
                .toList();

        List<PuntoriRaportiResponse.Borxh> borxhet = borxhiRepository
                .findTeMuajitPaTeAnuluara(idPuntorit, fillimi.atStartOfDay(), ym.plusMonths(1).atDay(1).atStartOfDay())
                .stream()
                .map(RaportiPuntoritService::borxh)
                .toList();

        return new PuntoriRaportiResponse(m, v, ditetEPunes, paga, pagesat, borxhet,
                ePaguar, paga.subtract(ePaguar));
    }

    private static PuntoriRaportiResponse.Pagesa pagesa(PagesaPuntorit p) {
        menaxheri m = p.getMenaxheri();
        BigDecimal tap = p.getTap();
        Integer pensioni = p.getKontributiPensionit();
        return new PuntoriRaportiResponse.Pagesa(
                p.getId(),
                p.getPagesaBruto(),
                tap != null && tap.signum() > 0,
                tap,
                pensioni != null && pensioni > 0,
                pensioni,
                p.getDataLeshimit(),
                m == null ? null : m.getId(),
                m == null ? null : m.getEmri(),
                m == null ? null : m.getMbiemri(),
                p.getPershkrimi()
        );
    }

    private static PuntoriRaportiResponse.Borxh borxh(Borxhi b) {
        menaxheri m = b.getMenaxheri();
        var dataEKerkeses = b.getKerkesa() != null && b.getKerkesa().getDataKrijimit() != null
                ? b.getKerkesa().getDataKrijimit()
                : b.getDataEAprovimit();
        return new PuntoriRaportiResponse.Borxh(
                b.getId(),
                b.getShuma(),
                b.getPaguar(),
                m == null ? null : m.getId(),
                m == null ? null : m.getEmri(),
                m == null ? null : m.getMbiemri(),
                dataEKerkeses,
                b.getDataEAprovimit(),
                b.getDataEPerfundimit(),
                b.getDataEPlanifikuarEKthimit(),
                b.getMetodaEPageses(),
                b.getStatusi()
        );
    }
}
