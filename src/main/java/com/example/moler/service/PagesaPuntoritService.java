package com.example.moler.service;

import com.example.moler.dto.Notification.Marresi;
import com.example.moler.dto.Pagesa.PagesaResponse;
import com.example.moler.dto.Pagesa.PerditesoPagesenRequest;
import com.example.moler.dto.Pagesa.RegjistroPagesenRequest;
import com.example.moler.exception.KonfliktException;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.PagesaPuntorit;
import com.example.moler.model.menaxheri;
import com.example.moler.model.puntori;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.PagesaPuntoritRepository;
import com.example.moler.repository.PuntoriRepository;
import com.example.moler.publik.OfertaFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Worker payments (pagesat_puntoreve), one or more per month. Any manager can manage any worker's payments. */
@Service
public class PagesaPuntoritService {

    private final PagesaPuntoritRepository pagesaRepository;
    private final PuntoriRepository puntoriRepository;
    private final NotificationService notificationService;
    private final MenaxheriRepository menaxheriRepository;

    private static final Logger log = LoggerFactory.getLogger(PagesaPuntoritService.class);

    public PagesaPuntoritService(PagesaPuntoritRepository pagesaRepository,
                                 PuntoriRepository puntoriRepository,
                                 NotificationService notificationService,
                                 MenaxheriRepository menaxheriRepository) {
        this.menaxheriRepository = menaxheriRepository;
        this.pagesaRepository = pagesaRepository;
        this.puntoriRepository = puntoriRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public PagesaResponse regjistro(RegjistroPagesenRequest request, Long idMenaxheritAktual) {

        if (request == null) {
            throw new IllegalArgumentException("Te dhenat e pageses mungojne.");
        }
        if (request.idPuntorit() == null) {
            throw new IllegalArgumentException("Puntori eshte i detyrueshem.");
        }
        if (request.muaji() == null) {
            throw new IllegalArgumentException("Muaji eshte i detyrueshem.");
        }

        puntori p = puntoriRepository.findMeBllokimById(request.idPuntorit())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Puntori nuk ekziston: " + request.idPuntorit()));

        // Manager from the body, else the logged-in manager
        Long idMenaxherit = request.idMenaxherit() != null ? request.idMenaxherit() : idMenaxheritAktual;
        menaxheri m = idMenaxherit == null ? null : menaxheriRepository.findById(idMenaxherit)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Menaxheri nuk ekziston: " + idMenaxherit));

        String pershkrimi = pershkrimi(request.pershkrimi());

        LocalDate muaji = request.muaji().withDayOfMonth(1);

        BigDecimal pagesaBruto = shuma(request.pagesaBruto(), "Pagesa bruto", true);

        // Several payments per month are allowed; only an accidental repeat is refused.
        // The worker's row is locked above, so two simultaneous taps can't both pass.
        if (pagesaRepository.countTeNjejtaNeMinutenEFundit(p.getId(), muaji, pagesaBruto) > 0) {
            throw new KonfliktException(
                    "Kjo pagese sapo u regjistrua. Nese doni ta regjistroni perseri, prisni nje minute.");
        }

        PagesaPuntorit pagesa = new PagesaPuntorit();
        pagesa.setPuntori(p);
        pagesa.setMenaxheri(m);
        pagesa.setPershkrimi(pershkrimi);
        pagesa.setMuaji(muaji);
        pagesa.setPagesaBruto(pagesaBruto);
        pagesa.setTap(shuma(request.tap(), "TAP", false));
        pagesa.setKontributiPensionit(kontributi(request.kontributiPensionit()));

        // Flush now so a DB error fails inside this call
        PagesaPuntorit ruajtur = pagesaRepository.saveAndFlush(pagesa);

        njoftoPuntorin(ruajtur);

        return toResponse(ruajtur);
    }

    /** Total gross of the given payments (0.00 if none). */
    static BigDecimal totaliBruto(Collection<PagesaPuntorit> pagesat) {
        return pagesat.stream()
                .map(PagesaPuntorit::getPagesaBruto)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    // Sent after commit (NotificationService); a failure never undoes the payment
    private void njoftoPuntorin(PagesaPuntorit p) {
        try {
            Map<String, Object> data = new java.util.LinkedHashMap<>();
            data.put("tipi", "pagesa_leshuar");
            data.put("idPageses", p.getId());
            data.put("muaji", p.getMuaji().toString());

            notificationService.dergo(
                    List.of(Marresi.puntor(p.getPuntori().getId())),
                    "Paga u leshua",
                    mesazhiIPages(p),
                    data
            );
        } catch (Exception e) {
            log.warn("Could not notify worker about payment {}: {}", p.getId(), e.getMessage());
        }
    }

    // "Paga juaj per muajin dhjetor 2026 eshte leshuar me date 9 dhjetor 2026. Totali bruto: 450,00 €. TAP: 20,00 €. ..."
    static String mesazhiIPages(PagesaPuntorit p) {

        List<String> pjeset = new ArrayList<>();

        String leshuar = p.getDataLeshimit() == null
                ? ""
                : " me date " + OfertaFormat.data(p.getDataLeshimit());

        pjeset.add("Paga juaj per muajin " + OfertaFormat.muajiViti(p.getMuaji())
                + " eshte leshuar" + leshuar + ".");
        pjeset.add("Totali bruto: " + OfertaFormat.para(p.getPagesaBruto()) + ".");

        if (p.getTap() != null) {
            pjeset.add("TAP: " + OfertaFormat.para(p.getTap()) + ".");
        }
        if (p.getKontributiPensionit() != null) {
            pjeset.add("Kontributi pensional: "
                    + OfertaFormat.para(BigDecimal.valueOf(p.getKontributiPensionit())) + ".");
        }

        return String.join(" ", pjeset);
    }

    @Transactional(readOnly = true)
    public List<PagesaResponse> pagesatEPuntorit(Long idPuntorit) {

        if (!puntoriRepository.existsById(idPuntorit)) {
            throw new ResourceNotFoundException("Puntori nuk ekziston: " + idPuntorit);
        }

        return pagesaRepository.findByPuntori_IdOrderByMuajiDescIdDesc(idPuntorit)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public PagesaResponse perditeso(Long id, PerditesoPagesenRequest request) {

        if (request == null
                || (request.pagesaBruto() == null
                    && request.tap() == null
                    && request.kontributiPensionit() == null
                    && request.pershkrimi() == null)) {
            throw new IllegalArgumentException(
                    "Dergoni te pakten nje fushe: pagesaBruto, tap, kontributiPensionit ose pershkrimi.");
        }

        PagesaPuntorit pagesa = gjej(id);

        if (request.pagesaBruto() != null) {
            pagesa.setPagesaBruto(shuma(request.pagesaBruto(), "Pagesa bruto", true));
        }
        if (request.tap() != null) {
            pagesa.setTap(shuma(request.tap(), "TAP", false));
        }
        if (request.kontributiPensionit() != null) {
            pagesa.setKontributiPensionit(kontributi(request.kontributiPensionit()));
        }
        if (request.pershkrimi() != null) {
            // "" or blank -> null (removes the description)
            pagesa.setPershkrimi(pershkrimi(request.pershkrimi()));
        }

        return toResponse(pagesaRepository.saveAndFlush(pagesa));
    }

    @Transactional
    public void fshi(Long id) {
        pagesaRepository.delete(gjej(id));
    }

    private PagesaPuntorit gjej(Long id) {
        return pagesaRepository.findWithPuntoriById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pagesa nuk u gjet: " + id));
    }

    // Non-negative, at most 2 decimals, fits DECIMAL(18,2)
    static BigDecimal shuma(BigDecimal value, String field, boolean required) {

        if (value == null) {
            if (required) {
                throw new IllegalArgumentException(field + " eshte e detyrueshme.");
            }
            return null;
        }

        if (value.signum() < 0) {
            throw new IllegalArgumentException(field + " nuk mund te jete negative.");
        }

        BigDecimal v;
        try {
            v = value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    field + " mund te kete me se shumti 2 shifra pas presjes.");
        }

        if (v.precision() - v.scale() > 16) {
            throw new IllegalArgumentException(field + " eshte shume e madhe.");
        }

        return v;
    }

    // Optional, trimmed, empty -> null, max 500
    static String pershkrimi(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim();
        if (v.length() > 500) {
            throw new IllegalArgumentException("Pershkrimi mund te kete me se shumti 500 karaktere.");
        }
        return v;
    }

    static Integer kontributi(Integer value) {
        if (value != null && value < 0) {
            throw new IllegalArgumentException("Kontributi i pensionit nuk mund te jete negativ.");
        }
        return value;
    }

    private PagesaResponse toResponse(PagesaPuntorit p) {
        puntori pu = p.getPuntori();
        menaxheri m = p.getMenaxheri();
        return new PagesaResponse(
                p.getId(),
                pu.getId(),
                pu.getEmri(),
                pu.getMbiemri(),
                m == null ? null : m.getId(),
                m == null ? null : m.getEmri(),
                m == null ? null : m.getMbiemri(),
                p.getPershkrimi(),
                p.getMuaji(),
                p.getPagesaBruto(),
                p.getTap(),
                p.getKontributiPensionit(),
                p.getDataLeshimit()
        );
    }
}
