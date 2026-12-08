package com.example.moler.service;

import com.example.moler.dto.Raporti.RaportiFinanciarResponse;
import com.example.moler.dto.Raporti.RaportiFinanciarResponse.ProjektiFinanciar;
import com.example.moler.dto.Tatimet.TvshLlogaritur;
import com.example.moler.model.klienti;
import com.example.moler.model.projekti;
import com.example.moler.model.projektidetajet;
import com.example.moler.repository.PrezencaPuntoreveRepository;
import com.example.moler.repository.ProjektiDetajetRepository;
import com.example.moler.repository.ProjektiMaterialiRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Financial report for managers: revenue, VAT and costs of completed projects. */
@Service
public class RaportiFinanciarService {

    private static final ZoneId ZONA = ZoneId.of("Europe/Skopje");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final ProjektiDetajetRepository projektiDetajetRepository;
    private final ProjektiMaterialiRepository projektiMaterialiRepository;
    private final PrezencaPuntoreveRepository prezencaRepository;
    private final TatimService tatimService;

    public RaportiFinanciarService(
            ProjektiDetajetRepository projektiDetajetRepository,
            ProjektiMaterialiRepository projektiMaterialiRepository,
            PrezencaPuntoreveRepository prezencaRepository,
            TatimService tatimService
    ) {
        this.projektiDetajetRepository = projektiDetajetRepository;
        this.projektiMaterialiRepository = projektiMaterialiRepository;
        this.prezencaRepository = prezencaRepository;
        this.tatimService = tatimService;
    }

    /**
     * @param nga  first completion day (inclusive), null = no lower limit
     * @param deri last completion day (inclusive), null = no upper limit
     * With no dates every completed project is listed, also those without dita_perfundimit.
     */
    @Transactional(readOnly = true)
    public RaportiFinanciarResponse raporti(LocalDate nga, LocalDate deri) {

        if (nga != null && deri != null && nga.isAfter(deri)) {
            throw new IllegalArgumentException("Data 'nga' nuk mund te jete pas dates 'deri'");
        }

        List<projektidetajet> projektet = (nga == null && deri == null)
                ? projektiDetajetRepository.findPerfunduara()
                : projektiDetajetRepository.findPerfunduaraNePeriudhe(
                        (nga == null ? LocalDate.of(1900, 1, 1) : nga).atStartOfDay(),
                        (deri == null ? LocalDate.of(9999, 12, 30) : deri).plusDays(1).atStartOfDay());

        Map<Long, BigDecimal> materialet = kostoMaterialeve();
        Map<Long, BigDecimal> puntoret = kostoPuntoreve();

        // VAT rate read once per date, not once per project
        Map<LocalDate, TvshLlogaritur> tvshSipasDates = new HashMap<>();
        LocalDate sot = LocalDate.now(ZONA);

        List<ProjektiFinanciar> rreshtat = new ArrayList<>();

        for (projektidetajet d : projektet) {
            projekti p = d.getProjekti();
            klienti k = p.getKlienti();

            BigDecimal pagesa = shkalla(d.getPagesa());
            LocalDate dataTvsh = d.getDitaPerfundimit() != null
                    ? d.getDitaPerfundimit().toLocalDate()
                    : sot;
            TvshLlogaritur norma = tvshSipasDates.computeIfAbsent(
                    dataTvsh, dt -> tatimService.llogaritTvsh(new BigDecimal("100"), dt));
            BigDecimal tvsh = pagesa.multiply(norma.perqindja())
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

            BigDecimal kostoPuntoreve = shkalla(puntoret.get(p.getId()));
            BigDecimal kostoMaterialeve = shkalla(materialet.get(p.getId()));
            BigDecimal totali = pagesa.add(tvsh);
            LocalDateTime perfundimi = d.getDitaPerfundimit();

            rreshtat.add(new ProjektiFinanciar(
                    p.getId(),
                    p.getEmri(),
                    p.getLokacioni(),
                    k == null ? null : k.getId(),
                    k == null ? null : k.getEmri(),
                    k == null ? null : k.getMbiemri(),
                    perfundimi == null ? null : perfundimi.toLocalDate(),
                    perfundimi == null ? null : perfundimi.toLocalTime().withSecond(0).withNano(0),
                    pagesa,
                    norma.tvshAktiv(),
                    norma.perqindja(),
                    tvsh,
                    totali,
                    kostoPuntoreve,
                    kostoMaterialeve,
                    pagesa.subtract(kostoPuntoreve).subtract(kostoMaterialeve)
            ));
        }

        return new RaportiFinanciarResponse(rreshtat);
    }

    private Map<Long, BigDecimal> kostoMaterialeve() {
        Map<Long, BigDecimal> kosto = new HashMap<>();
        for (Object[] r : projektiMaterialiRepository.findKostoMaterialevePerProjektPerfunduar()) {
            kosto.put(((Number) r[0]).longValue(), numer(r[1]));
        }
        return kosto;
    }

    /**
     * Labor cost per project from verified attendance. A day logged on several projects is
     * split evenly between them (all of them, completed or not), so it is never counted twice.
     */
    private Map<Long, BigDecimal> kostoPuntoreve() {

        // idPrezences -> [pagesaSot, projects of that day]
        Map<Long, BigDecimal> pagesaDites = new LinkedHashMap<>();
        Map<Long, List<Long>> projektetEDites = new HashMap<>();

        for (Object[] r : prezencaRepository.findPagesatPerProjektPerfunduar()) {
            Long idPrezences = ((Number) r[0]).longValue();
            pagesaDites.putIfAbsent(idPrezences, numer(r[1]));
            projektetEDites.computeIfAbsent(idPrezences, x -> new ArrayList<>()).add(((Number) r[2]).longValue());
        }

        Map<Long, BigDecimal> kosto = new HashMap<>();
        pagesaDites.forEach((idPrezences, pagesa) -> {
            List<Long> ids = projektetEDites.get(idPrezences);
            BigDecimal pjesa = pagesa.divide(BigDecimal.valueOf(ids.size()), 6, RoundingMode.HALF_UP);
            for (Long idProjektit : ids) {
                kosto.merge(idProjektit, pjesa, BigDecimal::add);
            }
        });
        return kosto;
    }

    private static BigDecimal numer(Object v) {
        if (v == null) return BigDecimal.ZERO;
        return v instanceof BigDecimal b ? b : new BigDecimal(v.toString());
    }

    private static BigDecimal shkalla(BigDecimal v) {
        return v == null ? ZERO : v.setScale(2, RoundingMode.HALF_UP);
    }
}
