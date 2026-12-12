package com.example.moler.service;

import com.example.moler.dto.Borxhi.BorxhiResponse;
import com.example.moler.dto.Borxhi.PerditesoBorxhinRequest;
import com.example.moler.dto.Borxhi.RegjistroBorxhinRequest;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Borxhi;
import com.example.moler.model.menaxheri;
import com.example.moler.model.puntori;
import com.example.moler.repository.BorxhiRepository;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.PuntoriRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/** Worker debts (borxhet). Any manager can manage any worker's debts. */
@Service
public class BorxhiService {

    // k = kompensim i rroges, t = tjeter
    private static final Set<String> METODAT = Set.of("k", "t");

    private final BorxhiRepository borxhiRepository;
    private final PuntoriRepository puntoriRepository;
    private final MenaxheriRepository menaxheriRepository;

    public BorxhiService(BorxhiRepository borxhiRepository,
                         PuntoriRepository puntoriRepository,
                         MenaxheriRepository menaxheriRepository) {
        this.borxhiRepository = borxhiRepository;
        this.puntoriRepository = puntoriRepository;
        this.menaxheriRepository = menaxheriRepository;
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

        if (request == null
                || (request.shuma() == null
                    && request.metodaEPageses() == null
                    && request.dataEPlanifikuarEKthimit() == null
                    && !hiqDaten)) {
            throw new IllegalArgumentException(
                    "Dergoni te pakten nje fushe: shuma, metodaEPageses, dataEPlanifikuarEKthimit ose hiqDatenEKthimit.");
        }
        if (hiqDaten && request.dataEPlanifikuarEKthimit() != null) {
            throw new IllegalArgumentException(
                    "Dergoni ose dataEPlanifikuarEKthimit ose hiqDatenEKthimit, jo te dyja.");
        }

        Borxhi borxhi = gjej(id);

        if (request.shuma() != null) {
            borxhi.setShuma(PagesaPuntoritService.shuma(request.shuma(), "Shuma", true));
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
                b.getDataEPlanifikuarEKthimit()
        );
    }
}
