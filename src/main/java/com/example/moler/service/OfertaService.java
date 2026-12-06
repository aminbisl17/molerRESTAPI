package com.example.moler.service;

import com.example.moler.dto.Klienti.UpdateKlientiRequest;
import com.example.moler.dto.Oferta.KrijoOfertenRequest;
import com.example.moler.dto.Oferta.NdryshoStatusinOfertesRequest;
import com.example.moler.dto.Oferta.OfertaResponse;
import com.example.moler.dto.Oferta.PerditesoOfertenRequest;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;
import com.example.moler.model.projekti;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.OfertaRepository;
import com.example.moler.repository.ProjektiRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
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
    private final ProjektiRepository projektiRepository;

    public OfertaService(
            OfertaRepository ofertaRepository,
            MenaxheriRepository menaxheriRepository,
            KlientiService klientiService,
            ProjektiRepository projektiRepository
    ) {
        this.ofertaRepository = ofertaRepository;
        this.menaxheriRepository = menaxheriRepository;
        this.klientiService = klientiService;
        this.projektiRepository = projektiRepository;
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
        o.setDataSkadimit(request.dataSkadimit());

        if (request.idProjektit() != null) {
            o.setProjekti(projektiPerKlientin(request.idProjektit(), k));
        }

        // Only draft or sent on create; accept / reject go through PATCH /statusi
        if (request.statusi() != null && !request.statusi().isBlank()) {
            String statusi = request.statusi().trim().toLowerCase();
            if (!statusi.equals(Oferta.STATUSI_DRAFT) && !statusi.equals(Oferta.STATUSI_DERGUAR)) {
                throw new IllegalArgumentException(
                        "Oferta e re mund te jete vetem 'd' (draft) ose 's' (derguar)."
                );
            }
            o.setStatusi(statusi);
        }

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

    @Transactional(readOnly = true)
    public List<OfertaResponse> ofertatEProjektit(Long idProjektit) {

        if (!projektiRepository.existsById(idProjektit)) {
            throw new ResourceNotFoundException(
                    "Projekti me ID " + idProjektit + " nuk ekziston."
            );
        }

        return ofertaRepository.findByProjekti_IdOrderByDataKrijimitDesc(idProjektit)
                .stream()
                .map(OfertaResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OfertaResponse merr(Long id) {
        return OfertaResponse.from(findOferta(id));
    }

    // Any status can be set (also back to draft, to fix mistakes). The DB trigger
    // fills data_pranimit ('a') / data_anulimit ('r') and clears them when the
    // status leaves 'a' / 'r'. The rejection reason is kept only for 'r'.
    @Transactional
    public OfertaResponse ndryshoStatusin(Long id, NdryshoStatusinOfertesRequest request) {

        if (request == null || request.statusi() == null || request.statusi().isBlank()) {
            throw new IllegalArgumentException("Statusi eshte i detyrueshem.");
        }

        String statusi = request.statusi().trim().toLowerCase();

        if (!Oferta.STATUSET.contains(statusi)) {
            throw new IllegalArgumentException(
                    "Statusi duhet te jete 'd', 's', 'a', 'r' ose 'e'."
            );
        }

        Oferta o = findOferta(id);

        o.setStatusi(statusi);
        o.setPershkrimiAnulimit(
                statusi.equals(Oferta.STATUSI_REFUZUAR)
                        ? optional(request.pershkrimiAnulimit())
                        : null
        );

        // data_pranimit / data_anulimit are read back after the update (@Generated)
        return OfertaResponse.from(ofertaRepository.saveAndFlush(o));
    }

    @Transactional
    public OfertaResponse perditeso(Long id, PerditesoOfertenRequest request) {

        Oferta o = findOferta(id);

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

        projekti projekti = o.getProjekti();
        if (Boolean.TRUE.equals(request.hiqProjektin())) {
            projekti = null;
        } else if (request.idProjektit() != null) {
            projekti = projektiPerKlientin(request.idProjektit(), o.getKlienti());
        }

        LocalDateTime dataSkadimit = Boolean.TRUE.equals(request.hiqDataSkadimit())
                ? null
                : request.dataSkadimit() != null ? request.dataSkadimit() : o.getDataSkadimit();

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
        o.setProjekti(projekti);
        o.setDataSkadimit(dataSkadimit);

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

    private Oferta findOferta(Long id) {
        return ofertaRepository.findWithDetajetById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Oferta me ID " + id + " nuk ekziston."
                ));
    }

    // The project must exist and belong to the offer's client (when both have one)
    private projekti projektiPerKlientin(Long idProjektit, klienti k) {

        projekti p = projektiRepository.findById(idProjektit)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Projekti me ID " + idProjektit + " nuk ekziston."
                ));

        if (k != null && p.getKlienti() != null
                && !p.getKlienti().getId().equals(k.getId())) {
            throw new IllegalArgumentException(
                    "Projekti nuk i perket klientit te kesaj oferte."
            );
        }

        return p;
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
