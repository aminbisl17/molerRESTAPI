package com.example.moler.service;

import com.example.moler.dto.Pagesa.PagesaResponse;
import com.example.moler.dto.Pagesa.PerditesoPagesenRequest;
import com.example.moler.dto.Pagesa.RegjistroPagesenRequest;
import com.example.moler.exception.KonfliktException;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.PagesaPuntorit;
import com.example.moler.model.puntori;
import com.example.moler.repository.PagesaPuntoritRepository;
import com.example.moler.repository.PuntoriRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/** Monthly worker payments (pagesat_puntoreve). Any manager can manage any worker's payments. */
@Service
public class PagesaPuntoritService {

    private final PagesaPuntoritRepository pagesaRepository;
    private final PuntoriRepository puntoriRepository;

    public PagesaPuntoritService(PagesaPuntoritRepository pagesaRepository,
                                 PuntoriRepository puntoriRepository) {
        this.pagesaRepository = pagesaRepository;
        this.puntoriRepository = puntoriRepository;
    }

    @Transactional
    public PagesaResponse regjistro(RegjistroPagesenRequest request) {

        if (request == null) {
            throw new IllegalArgumentException("Te dhenat e pageses mungojne.");
        }
        if (request.idPuntorit() == null) {
            throw new IllegalArgumentException("Puntori eshte i detyrueshem.");
        }
        if (request.muaji() == null) {
            throw new IllegalArgumentException("Muaji eshte i detyrueshem.");
        }

        puntori p = puntoriRepository.findById(request.idPuntorit())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Puntori nuk ekziston: " + request.idPuntorit()));

        LocalDate muaji = request.muaji().withDayOfMonth(1);

        if (pagesaRepository.existsByPuntori_IdAndMuaji(p.getId(), muaji)) {
            throw new KonfliktException("Pagesa per kete puntor per kete muaj ekziston tashme.");
        }

        PagesaPuntorit pagesa = new PagesaPuntorit();
        pagesa.setPuntori(p);
        pagesa.setMuaji(muaji);
        pagesa.setPagesaBruto(shuma(request.pagesaBruto(), "Pagesa bruto", true));
        pagesa.setTap(shuma(request.tap(), "TAP", false));
        pagesa.setKontributiPensionit(kontributi(request.kontributiPensionit()));

        // Flush now so a double tap (UQ_pagesat_puntoreve_puntori_muaji) fails inside this call
        return toResponse(pagesaRepository.saveAndFlush(pagesa));
    }

    @Transactional(readOnly = true)
    public List<PagesaResponse> pagesatEPuntorit(Long idPuntorit) {

        if (!puntoriRepository.existsById(idPuntorit)) {
            throw new ResourceNotFoundException("Puntori nuk ekziston: " + idPuntorit);
        }

        return pagesaRepository.findByPuntori_IdOrderByMuajiDesc(idPuntorit)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public PagesaResponse perditeso(Long id, PerditesoPagesenRequest request) {

        if (request == null
                || (request.pagesaBruto() == null
                    && request.tap() == null
                    && request.kontributiPensionit() == null)) {
            throw new IllegalArgumentException(
                    "Dergoni te pakten nje fushe: pagesaBruto, tap ose kontributiPensionit.");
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

    static Integer kontributi(Integer value) {
        if (value != null && value < 0) {
            throw new IllegalArgumentException("Kontributi i pensionit nuk mund te jete negativ.");
        }
        return value;
    }

    private PagesaResponse toResponse(PagesaPuntorit p) {
        puntori pu = p.getPuntori();
        return new PagesaResponse(
                p.getId(),
                pu.getId(),
                pu.getEmri(),
                pu.getMbiemri(),
                p.getMuaji(),
                p.getPagesaBruto(),
                p.getTap(),
                p.getKontributiPensionit(),
                p.getDataLeshimit()
        );
    }
}
