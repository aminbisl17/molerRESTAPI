package com.example.moler.service;

import com.example.moler.dto.Klienti.UpdateKlientiRequest;
import com.example.moler.dto.Oferta.KrijoOfertenRequest;
import com.example.moler.dto.Oferta.OfertaResponse;
import com.example.moler.dto.Oferta.PerditesoOfertenRequest;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.OfertaRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Offers (price quotes) for clients. Any manager can see and edit the
 * offers of any client; the creator is the manager from the JWT.
 */
@Service
public class OfertaService {

    private final OfertaRepository ofertaRepository;
    private final MenaxheriRepository menaxheriRepository;
    private final KlientiService klientiService;

    public OfertaService(
            OfertaRepository ofertaRepository,
            MenaxheriRepository menaxheriRepository,
            KlientiService klientiService
    ) {
        this.ofertaRepository = ofertaRepository;
        this.menaxheriRepository = menaxheriRepository;
        this.klientiService = klientiService;
    }

    @Transactional
    public OfertaResponse krijo(Long idMenaxherit, KrijoOfertenRequest request) {

        menaxheri m = menaxheriRepository.findById(idMenaxherit)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Menaxheri me ID " + idMenaxherit + " nuk ekziston."
                ));

        klienti k = klientiService.findKlienti(request.idKlientit());

        Oferta o = new Oferta();
        o.setMenaxheri(m);
        o.setKlienti(k);
        o.setLokacioni(required(request.lokacioni(), "Lokacioni", 255));
        o.setSiperfaqja(decimal(request.siperfaqja(), "Siperfaqja", 8));
        o.setAmbienti(optional(request.ambienti(), "Ambienti", 255));
        o.setPershkrimi(optional(request.pershkrimi()));
        o.setPagesa(decimal(request.pagesa(), "Pagesa", 16));
        o.setTvsh(tvsh(request.tvsh()));

        // Flush so constraint errors surface here; data_krijimit is read back from the DB
        return OfertaResponse.from(ofertaRepository.saveAndFlush(o));
    }

    @Transactional(readOnly = true)
    public List<OfertaResponse> ofertatEKlientit(Long idKlientit) {

        klientiService.findKlienti(idKlientit);

        return ofertaRepository.findByKlienti_IdOrderByDataKrijimitDesc(idKlientit)
                .stream()
                .map(OfertaResponse::from)
                .toList();
    }

    @Transactional
    public OfertaResponse perditeso(Long id, PerditesoOfertenRequest request) {

        Oferta o = ofertaRepository.findWithDetajetById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Oferta me ID " + id + " nuk ekziston."
                ));

        // Validate everything before changing anything
        String lokacioni = request.lokacioni() != null
                ? required(request.lokacioni(), "Lokacioni", 255) : o.getLokacioni();
        BigDecimal siperfaqja = request.siperfaqja() != null
                ? decimal(request.siperfaqja(), "Siperfaqja", 8) : o.getSiperfaqja();
        String ambienti = request.ambienti() != null
                ? optional(request.ambienti(), "Ambienti", 255) : o.getAmbienti();
        String pershkrimi = request.pershkrimi() != null
                ? optional(request.pershkrimi()) : o.getPershkrimi();
        BigDecimal pagesa = request.pagesa() != null
                ? decimal(request.pagesa(), "Pagesa", 16) : o.getPagesa();
        Integer tvsh = request.tvsh() != null ? tvsh(request.tvsh()) : o.getTvsh();

        if (request.numriITelefonit() != null) {

            if (o.getKlienti() == null) {
                throw new IllegalArgumentException(
                        "Oferta nuk ka klient, numri i telefonit nuk mund te ndryshohet."
                );
            }

            // Same rules as PUT /klienti/{id}: unique phone, empty string removes it
            klientiService.updateKlienti(
                    o.getKlienti().getId(),
                    new UpdateKlientiRequest(null, null, request.numriITelefonit(), null)
            );
        }

        o.setLokacioni(lokacioni);
        o.setSiperfaqja(siperfaqja);
        o.setAmbienti(ambienti);
        o.setPershkrimi(pershkrimi);
        o.setPagesa(pagesa);
        o.setTvsh(tvsh);

        return OfertaResponse.from(ofertaRepository.saveAndFlush(o));
    }

    @Transactional
    public void fshi(Long id) {

        Oferta o = ofertaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Oferta me ID " + id + " nuk ekziston."
                ));

        ofertaRepository.delete(o);
        ofertaRepository.flush();
    }

    // Non-negative, at most 2 decimals and maxIntegerDigits digits before the point
    private BigDecimal decimal(BigDecimal value, String field, int maxIntegerDigits) {

        if (value == null) {
            throw new IllegalArgumentException(field + " eshte e detyrueshme.");
        }

        if (value.signum() < 0) {
            throw new IllegalArgumentException(field + " nuk mund te jete negative.");
        }

        BigDecimal v;
        try {
            v = value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    field + " mund te kete me se shumti 2 shifra pas presjes."
            );
        }

        if (v.precision() - v.scale() > maxIntegerDigits) {
            throw new IllegalArgumentException(field + " eshte shume e madhe.");
        }

        return v;
    }

    private Integer tvsh(Integer value) {

        if (value != null && value < 0) {
            throw new IllegalArgumentException("TVSH nuk mund te jete negative.");
        }

        return value;
    }

    private String required(String value, String field, int maxLength) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " eshte i detyrueshem.");
        }

        return checkLength(value.trim(), field, maxLength);
    }

    private String optional(String value, String field, int maxLength) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return checkLength(value.trim(), field, maxLength);
    }

    // No length limit (NVARCHAR(MAX)); blank -> null
    private String optional(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    private String checkLength(String value, String field, int maxLength) {

        if (value.length() > maxLength) {
            throw new IllegalArgumentException(
                    field + " nuk mund te kaloje " + maxLength + " karaktere."
            );
        }

        return value;
    }
}
