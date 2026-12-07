package com.example.moler.service;

import com.example.moler.dto.Klienti.UpdateKlientiRequest;
import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.Oferta.KrijoLinkunRequest;
import com.example.moler.dto.Oferta.KrijoOfertenRequest;
import com.example.moler.dto.Oferta.LinkuOfertesResponse;
import com.example.moler.dto.Oferta.NdryshoStatusinOfertesRequest;
import com.example.moler.dto.Oferta.OfertaResponse;
import com.example.moler.dto.Oferta.PerditesoOfertenRequest;
import com.example.moler.exception.KonfliktException;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;
import com.example.moler.model.projekti;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.OfertaRepository;
import com.example.moler.repository.ProjektiRepository;
import com.example.moler.publik.OfertaLinkuRegjistri;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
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
    private final OfertaLinkuRegjistri linkuRegjistri;

    // app.public-base-url, e.g. https://moleri.example.com (no trailing slash needed).
    // Empty = use the host of the current request.
    private final String publicBaseUrl;

    public OfertaService(
            OfertaRepository ofertaRepository,
            MenaxheriRepository menaxheriRepository,
            KlientiService klientiService,
            ProjektiRepository projektiRepository,
            OfertaLinkuRegjistri linkuRegjistri,
            @Value("${app.public-base-url:}") String publicBaseUrl
    ) {
        this.ofertaRepository = ofertaRepository;
        this.menaxheriRepository = menaxheriRepository;
        this.klientiService = klientiService;
        this.projektiRepository = projektiRepository;
        this.linkuRegjistri = linkuRegjistri;
        this.publicBaseUrl = publicBaseUrl == null ? "" : publicBaseUrl.trim();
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
        return toResponse(ofertaRepository.saveAndFlush(o));
    }

    @Transactional(readOnly = true)
    public List<OfertaResponse> ofertatEKlientit(Long idKlientit) {

        klientiService.findKlienti(idKlientit);

        return ofertaRepository.findByKlienti_IdOrderByDataKrijimitDesc(idKlientit)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Checks that an offer can become the source of a new project of this client:
     * exists (404), belongs to the client (400), accepted (400), not linked yet (409).
     * Called before the project is saved.
     */
    @Transactional
    public void validoPerProjektinERi(Long idOferta, Long idKlientit) {

        Oferta o = ofertaRepository.findWithDetajetById(idOferta)
                .orElseThrow(() -> new ResourceNotFoundException("Oferta nuk u gjet."));

        if (o.getKlienti() == null || !o.getKlienti().getId().equals(idKlientit)) {
            throw new IllegalArgumentException("Oferta nuk i përket këtij klienti.");
        }

        String statusi = o.getStatusi() == null ? null : o.getStatusi().trim();

        if (!Oferta.STATUSI_PRANUAR.equals(statusi)) {
            throw new IllegalArgumentException(
                    "Vetëm një ofertë e pranuar mund të lidhet me projektin.");
        }

        if (o.getProjekti() != null) {
            throw new KonfliktException("Kjo ofertë është lidhur tashmë me një projekt tjetër.");
        }
    }

    /**
     * Links the offer to the new project inside the caller's transaction.
     * 409 if it got linked (or left 'a') in the meantime, which rolls the project back too.
     */
    @Transactional
    public void lidhMeProjektinERi(Long idOferta, projekti p) {
        if (ofertaRepository.lidhMeProjektin(idOferta, p) == 0) {
            throw new KonfliktException("Kjo ofertë është lidhur tashmë me një projekt tjetër.");
        }
    }

    // Accepted offer (statusi 'a') linked to the project, the most recently accepted one; null if none
    @Transactional(readOnly = true)
    public OfertaResponse ofertaEPranuarEProjektit(Long idProjektit) {
        return ofertaRepository
                .findFirstByProjekti_IdAndStatusiOrderByDataPranimitDescIdDesc(idProjektit, "a")
                .map(this::toResponse)
                .orElse(null);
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
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OfertaResponse merr(Long id) {
        return toResponse(findOferta(id));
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
        return toResponse(ofertaRepository.saveAndFlush(o));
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

        return toResponse(ofertaRepository.saveAndFlush(o));
    }

    @Transactional
    public void fshi(Long id) {

        Oferta o = ofertaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Oferta me ID " + id + " nuk ekziston."
                ));

        ofertaRepository.delete(o);
        ofertaRepository.flush();

        // The public link stops working with the offer (a leftover row would
        // only give 404 anyway, since no offer has that token)
        if (o.getLinkToken() != null) {
            Long tenantId = TenantContext.getTenantId();
            pasCommit(() -> linkuRegjistri.fshiPerOferten(tenantId, id));
        }
    }

    /**
     * Public link for the client. Same token on every call (idempotent), unless
     * rigjenero = true: then a new token is made and the old link stops working.
     * A draft becomes sent (s); a/r/e offers keep their status (the client can
     * still see the final state).
     */
    @Transactional
    public LinkuOfertesResponse krijoLinkun(Long id, KrijoLinkunRequest request) {

        Oferta o = findOferta(id);
        Long tenantId = TenantContext.getTenantId();

        if (tenantId == null) {
            throw new IllegalStateException("Tenant is not set");
        }

        boolean rigjenero = request != null && Boolean.TRUE.equals(request.rigjenero());
        String iVjetri = o.getLinkToken();

        if (iVjetri == null || rigjenero) {

            String token = OfertaLinkuRegjistri.tokenIRi();

            // Own connection, committed now: if this transaction fails the row
            // points to no offer and the token just gives 404
            linkuRegjistri.shto(token, tenantId, o.getId());

            o.setLinkToken(token);
            o.setDataKrijimitLinkut(LocalDateTime.now(ZoneId.of("Europe/Skopje")));

            if (iVjetri != null) {
                pasCommit(() -> linkuRegjistri.fshi(iVjetri));
            }

        } else {
            linkuRegjistri.sigurohu(iVjetri, tenantId, o.getId());
        }

        if (Oferta.STATUSI_DRAFT.equals(o.getStatusi())) {
            o.setStatusi(Oferta.STATUSI_DERGUAR);
        }

        Oferta ruajtur = ofertaRepository.saveAndFlush(o);
        String url = linkUrl(ruajtur);

        return new LinkuOfertesResponse(url, ruajtur.getLinkToken(), OfertaResponse.from(ruajtur, url));
    }

    private void pasCommit(Runnable veprimi) {

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            veprimi.run();
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                veprimi.run();
            }
        });
    }

    private OfertaResponse toResponse(Oferta o) {
        return OfertaResponse.from(o, linkUrl(o));
    }

    private String linkUrl(Oferta o) {

        if (o.getLinkToken() == null) {
            return null;
        }

        String baza = publicBaseUrl;

        if (baza.isEmpty()) {
            try {
                baza = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
            } catch (IllegalStateException e) {
                return null; // no request (e.g. tests)
            }
        }

        if (baza.endsWith("/")) {
            baza = baza.substring(0, baza.length() - 1);
        }

        return baza + "/oferta/" + o.getLinkToken();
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
