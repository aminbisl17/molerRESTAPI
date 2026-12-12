package com.example.moler.service;

import com.example.moler.dto.Borxhi.BorxhiResponse;
import com.example.moler.dto.Borxhi.PerditesoBorxhinRequest;
import com.example.moler.dto.Borxhi.RegjistroBorxhinRequest;
import com.example.moler.exception.KonfliktException;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Borxhi;
import com.example.moler.model.Kerkesa;
import com.example.moler.model.menaxheri;
import com.example.moler.model.puntori;
import com.example.moler.repository.BorxhiRepository;
import com.example.moler.repository.KerkesaRepository;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.PuntoriRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

/** Worker debts (borxhet). Any manager can manage any worker's debts. */
@Service
public class BorxhiService {

    // k = kompensim i rroges, t = tjeter
    private static final Set<String> METODAT = Set.of("k", "t");

    // w = ne pritje, p = paguar, d = shtyre, c = anuluar
    private static final Set<String> STATUSET = Set.of("w", "p", "d", "c");

    private static final String E_ANULUAR = "c";

    // Status of an approved worker request
    private static final String KERKESA_E_APROVUAR = "a";

    private static final ZoneId ZONA = ZoneId.of("Europe/Skopje");

    private final BorxhiRepository borxhiRepository;
    private final PuntoriRepository puntoriRepository;
    private final MenaxheriRepository menaxheriRepository;
    private final KerkesaRepository kerkesaRepository;

    public BorxhiService(BorxhiRepository borxhiRepository,
                         PuntoriRepository puntoriRepository,
                         MenaxheriRepository menaxheriRepository,
                         KerkesaRepository kerkesaRepository) {
        this.borxhiRepository = borxhiRepository;
        this.puntoriRepository = puntoriRepository;
        this.menaxheriRepository = menaxheriRepository;
        this.kerkesaRepository = kerkesaRepository;
    }

    @Transactional
    public BorxhiResponse regjistro(RegjistroBorxhinRequest request, Long idMenaxherit) {

        if (request == null) {
            throw new IllegalArgumentException("Te dhenat e borxhit mungojne.");
        }
        if (request.idPuntorit() == null) {
            throw new IllegalArgumentException("Puntori eshte i detyrueshem.");
        }

        puntori p = puntoriRepository.findById(request.idPuntorit())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Puntori nuk ekziston: " + request.idPuntorit()));

        menaxheri m = menaxheriRepository.findById(idMenaxherit)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Menaxheri nuk ekziston: " + idMenaxherit));

        Borxhi borxhi = new Borxhi();
        borxhi.setPuntori(p);
        borxhi.setMenaxheri(m);
        borxhi.setShuma(PagesaPuntoritService.shuma(request.shuma(), "Shuma", true));
        borxhi.setMetodaEPageses(metoda(request.metodaEPageses()));
        borxhi.setDataEPlanifikuarEKthimit(request.dataEPlanifikuarEKthimit());
        borxhi.setPershkrimi(PagesaPuntoritService.pershkrimi(request.pershkrimi()));

        if (request.idKerkeses() != null) {
            Kerkesa kerkesa = kerkesaPerBorxh(request.idKerkeses(), p);
            if (borxhiRepository.existsByKerkesa_IdAndStatusiNot(kerkesa.getId(), E_ANULUAR)) {
                throw kerkesaEPerdorur();
            }
            borxhi.setKerkesa(kerkesa);
        }

        return toResponse(borxhiRepository.saveAndFlush(borxhi));
    }

    @Transactional(readOnly = true)
    public List<BorxhiResponse> teGjitha() {
        return borxhiRepository.findAllByOrderByDataEAprovimitDescIdDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BorxhiResponse> borxhetEPuntorit(Long idPuntorit) {

        if (!puntoriRepository.existsById(idPuntorit)) {
            throw new ResourceNotFoundException("Puntori nuk ekziston: " + idPuntorit);
        }

        return borxhiRepository.findByPuntori_IdOrderByDataEAprovimitDescIdDesc(idPuntorit)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public BorxhiResponse nje(Long id) {
        return toResponse(gjej(id));
    }

    @Transactional
    public BorxhiResponse perditeso(Long id, PerditesoBorxhinRequest request) {

        boolean hiqDaten = request != null && Boolean.TRUE.equals(request.hiqDatenEKthimit());

        boolean hiqShtyrjen = request != null && Boolean.TRUE.equals(request.hiqDatenEShtyrjes());

        boolean hiqKerkesen = request != null && Boolean.TRUE.equals(request.hiqKerkesen());

        if (request == null
                || (request.shuma() == null
                    && request.metodaEPageses() == null
                    && request.dataEPlanifikuarEKthimit() == null
                    && !hiqDaten
                    && request.paguar() == null
                    && request.statusi() == null
                    && request.pershkrimi() == null
                    && request.dataEShtyrjes() == null
                    && !hiqShtyrjen
                    && request.pershkrimiIShtyrjes() == null
                    && request.pershkrimiIAnulimit() == null
                    && request.idKerkeses() == null
                    && !hiqKerkesen)) {
            throw new IllegalArgumentException(
                    "Dergoni te pakten nje fushe: shuma, paguar, statusi, metodaEPageses, pershkrimi, "
                    + "dataEPlanifikuarEKthimit, hiqDatenEKthimit, dataEShtyrjes, hiqDatenEShtyrjes, "
                    + "pershkrimiIShtyrjes, pershkrimiIAnulimit, idKerkeses ose hiqKerkesen.");
        }
        if (hiqDaten && request.dataEPlanifikuarEKthimit() != null) {
            throw new IllegalArgumentException(
                    "Dergoni ose dataEPlanifikuarEKthimit ose hiqDatenEKthimit, jo te dyja.");
        }
        if (hiqShtyrjen && request.dataEShtyrjes() != null) {
            throw new IllegalArgumentException(
                    "Dergoni ose dataEShtyrjes ose hiqDatenEShtyrjes, jo te dyja.");
        }

        if (hiqKerkesen && request.idKerkeses() != null) {
            throw new IllegalArgumentException(
                    "Dergoni ose idKerkeses ose hiqKerkesen, jo te dyja.");
        }

        Borxhi borxhi = gjej(id);

        // Request link: checked before the debt is modified, otherwise Hibernate's auto-flush
        // before the check query would hit the unique index first. Also needed when only the
        // status is sent: a cancelled debt can't come back if its request has a new debt.
        String statusiRi = request.statusi() != null ? statusi(request.statusi()) : borxhi.getStatusi();
        Kerkesa kerkesa = hiqKerkesen ? null
                : request.idKerkeses() != null ? kerkesaPerBorxh(request.idKerkeses(), borxhi.getPuntori())
                : borxhi.getKerkesa();
        if (kerkesa != null
                && !E_ANULUAR.equals(statusiRi)
                && (request.idKerkeses() != null || request.statusi() != null)
                && borxhiRepository.existsByKerkesa_IdAndStatusiNotAndIdNot(kerkesa.getId(), E_ANULUAR, id)) {
            throw kerkesaEPerdorur();
        }

        // Checked on the final values: either of the two can change
        BigDecimal shuma = request.shuma() != null
                ? PagesaPuntoritService.shuma(request.shuma(), "Shuma", true)
                : borxhi.getShuma();
        BigDecimal paguar = request.paguar() != null
                ? PagesaPuntoritService.shuma(request.paguar(), "Shuma e paguar", true)
                : borxhi.getPaguar();
        if (paguar.compareTo(shuma) > 0) {
            throw new IllegalArgumentException(
                    "Shuma e paguar nuk mund te jete me e madhe se shuma e borxhit.");
        }
        borxhi.setShuma(shuma);
        borxhi.setPaguar(paguar);
        borxhi.setKerkesa(kerkesa);
        vendosStatusin(borxhi, statusiRi);

        if (request.pershkrimiIAnulimit() != null) {
            if (!"c".equals(borxhi.getStatusi())) {
                throw new IllegalArgumentException(
                        "Pershkrimi i anulimit lejohet vetem kur borxhi eshte i anuluar (c).");
            }
            borxhi.setPershkrimiIAnulimit(PagesaPuntoritService.pershkrimi(request.pershkrimiIAnulimit()));
        }
        if (request.pershkrimi() != null) {
            borxhi.setPershkrimi(PagesaPuntoritService.pershkrimi(request.pershkrimi()));
        }
        if (hiqShtyrjen) {
            borxhi.setDataEShtyrjes(null);
        } else if (request.dataEShtyrjes() != null) {
            borxhi.setDataEShtyrjes(request.dataEShtyrjes());
        }
        if (request.pershkrimiIShtyrjes() != null) {
            borxhi.setPershkrimiIShtyrjes(PagesaPuntoritService.pershkrimi(request.pershkrimiIShtyrjes()));
        }
        if (request.metodaEPageses() != null) {
            borxhi.setMetodaEPageses(metoda(request.metodaEPageses()));
        }
        if (hiqDaten) {
            borxhi.setDataEPlanifikuarEKthimit(null);
        } else if (request.dataEPlanifikuarEKthimit() != null) {
            borxhi.setDataEPlanifikuarEKthimit(request.dataEPlanifikuarEKthimit());
        }

        return toResponse(borxhiRepository.saveAndFlush(borxhi));
    }

    @Transactional
    public void fshi(Long id) {
        borxhiRepository.delete(gjej(id));
    }

    private Borxhi gjej(Long id) {
        return borxhiRepository.findWithPuntoriById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Borxhi nuk u gjet: " + id));
    }

    /** The request must exist, be approved and belong to the worker of the debt. */
    private Kerkesa kerkesaPerBorxh(Long idKerkeses, puntori p) {

        Kerkesa k = kerkesaRepository.findById(idKerkeses)
                .orElseThrow(() -> new ResourceNotFoundException("Kerkesa nuk u gjet: " + idKerkeses));

        if (p == null || k.getPuntori() == null || !p.getId().equals(k.getPuntori().getId())) {
            throw new IllegalArgumentException("Kerkesa nuk i takon puntorit te ketij borxhi.");
        }
        if (!KERKESA_E_APROVUAR.equals(k.getStatusi())) {
            throw new IllegalArgumentException("Kerkesa duhet te jete e aprovuar.");
        }
        return k;
    }

    private static KonfliktException kerkesaEPerdorur() {
        return new KonfliktException("Kjo kerkese eshte e lidhur tashme me nje borxh tjeter.");
    }

    /**
     * dataEPerfundimit exists only while the debt is "p", dataEAnulimit and its description only
     * while it is "c". Sending the current status again keeps the original date.
     */
    private static void vendosStatusin(Borxhi borxhi, String statusi) {

        if (statusi.equals(borxhi.getStatusi())) {
            return;
        }

        LocalDateTime tani = LocalDateTime.now(ZONA);
        borxhi.setStatusi(statusi);
        borxhi.setDataEPerfundimit("p".equals(statusi) ? tani : null);
        borxhi.setDataEAnulimit("c".equals(statusi) ? tani : null);
        borxhi.setPershkrimiIAnulimit(null);
    }

    private static String statusi(String value) {
        String v = value.trim().toLowerCase();
        if (!STATUSET.contains(v)) {
            throw new IllegalArgumentException(
                    "Statusi duhet te jete w (ne pritje), p (paguar), d (shtyre) ose c (anuluar).");
        }
        return v;
    }

    private static String metoda(String value) {
        String v = value == null ? "" : value.trim().toLowerCase();
        if (!METODAT.contains(v)) {
            throw new IllegalArgumentException(
                    "Metoda e pageses duhet te jete k (kompensim i rroges) ose t (tjeter).");
        }
        return v;
    }

    private BorxhiResponse toResponse(Borxhi b) {
        puntori p = b.getPuntori();
        menaxheri m = b.getMenaxheri();
        Kerkesa k = b.getKerkesa();
        return new BorxhiResponse(
                b.getId(),
                p == null ? null : p.getId(),
                p == null ? null : p.getEmri(),
                p == null ? null : p.getMbiemri(),
                m == null ? null : m.getId(),
                m == null ? null : m.getEmri(),
                m == null ? null : m.getMbiemri(),
                b.getShuma(),
                b.getMetodaEPageses(),
                b.getDataEAprovimit(),
                b.getDataEPlanifikuarEKthimit(),
                b.getPaguar(),
                b.getStatusi(),
                b.getPershkrimi(),
                b.getDataEPerfundimit(),
                b.getDataEShtyrjes(),
                b.getPershkrimiIShtyrjes(),
                b.getDataEAnulimit(),
                b.getPershkrimiIAnulimit(),
                k == null ? null : k.getId(),
                k == null ? null : k.getTitulli()
        );
    }
}
