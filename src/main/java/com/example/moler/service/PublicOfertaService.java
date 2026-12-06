package com.example.moler.service;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.Notification.Marresi;
import com.example.moler.dto.Oferta.PublicOfertaResponse;
import com.example.moler.exception.KonfliktException;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.publik.PublicOfertaPages;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.OfertaRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The client's side of the public offer link. The tenant is already set by
 * TenantFilter from the token; the offer is looked up by the same token inside
 * that tenant's schema, so a token never reaches another tenant's data.
 *
 * Accept / reject are conditional updates (WHERE statusi IN ('d','s') and not
 * expired), so double taps and concurrent requests get 409. The DB trigger sets
 * data_pranimit / data_anulimit, the same as PATCH /ofertat/{id}/statusi.
 * An expired d/s offer is marked 'e' when the link is used (there is no job
 * that expires offers in the background).
 */
@Service
public class PublicOfertaService {

    private static final Logger log = LoggerFactory.getLogger(PublicOfertaService.class);

    private static final ZoneId ZONA = ZoneId.of("Europe/Skopje");
    private static final int MAX_ARSYEJA = 255;

    static final String MSG_PRANUAR = "Kjo ofertë është pranuar tashmë.";
    static final String MSG_REFUZUAR = "Kjo ofertë është refuzuar tashmë.";
    static final String MSG_SKADUAR = "Kjo ofertë ka skaduar.";

    private final OfertaRepository ofertaRepository;
    private final MenaxheriRepository menaxheriRepository;
    private final NotificationService notificationService;
    private final TransactionTemplate transaksioni;
    private final Clock ora;

    @Autowired
    public PublicOfertaService(
            OfertaRepository ofertaRepository,
            MenaxheriRepository menaxheriRepository,
            NotificationService notificationService,
            PlatformTransactionManager transactionManager
    ) {
        this(ofertaRepository, menaxheriRepository, notificationService, transactionManager,
                Clock.system(ZONA));
    }

    PublicOfertaService(
            OfertaRepository ofertaRepository,
            MenaxheriRepository menaxheriRepository,
            NotificationService notificationService,
            PlatformTransactionManager transactionManager,
            Clock ora
    ) {
        this.ofertaRepository = ofertaRepository;
        this.menaxheriRepository = menaxheriRepository;
        this.notificationService = notificationService;
        this.transaksioni = new TransactionTemplate(transactionManager);
        this.ora = ora;
    }

    /** For the HTML route: does the token still point to an offer in this tenant? */
    public boolean ekziston(String token) {
        return Boolean.TRUE.equals(transaksioni.execute(s ->
                ofertaRepository.findByLinkToken(token).isPresent()));
    }

    /** The public JSON. Marks the first view and an expired d/s offer as 'e'. */
    public PublicOfertaResponse merr(String token) {

        Oferta o = transaksioni.execute(s -> {

            Oferta oferta = gjej(token);
            LocalDateTime tani = tani();

            int ndryshime = ofertaRepository.markoSkaduar(oferta.getId(), tani)
                    + ofertaRepository.shenoShikimin(oferta.getId(), tani);

            return ndryshime > 0 ? gjej(token) : oferta;
        });

        return PublicOfertaResponse.from(o, TenantContext.getTenantName());
    }

    public PublicOfertaResponse prano(String token) {
        return pergjigju(token, Oferta.STATUSI_PRANUAR, null);
    }

    public PublicOfertaResponse refuzo(String token, String pershkrimiAnulimit) {
        return pergjigju(token, Oferta.STATUSI_REFUZUAR, arsyeja(pershkrimiAnulimit));
    }

    private record Rezultati(Oferta oferta, String konflikti) {}

    private PublicOfertaResponse pergjigju(String token, String statusi, String arsyeja) {

        // Committed before any 409, so an expired offer stays marked 'e'
        Rezultati r = transaksioni.execute(s -> {

            Oferta o = gjej(token);
            LocalDateTime tani = tani();

            if (ofertaRepository.pergjigjuNeLink(o.getId(), statusi, arsyeja, tani) == 1) {
                return new Rezultati(gjej(token), null);
            }

            // Not allowed: already answered, expired, or just expired now
            ofertaRepository.markoSkaduar(o.getId(), tani);
            Oferta aktuale = gjej(token);

            return new Rezultati(aktuale, konflikti(aktuale.getStatusi()));
        });

        if (r.konflikti() != null) {
            throw new KonfliktException(r.konflikti());
        }

        njofto(r.oferta(), statusi, arsyeja);

        return PublicOfertaResponse.from(r.oferta(), TenantContext.getTenantName());
    }

    private String konflikti(String statusi) {
        return switch (statusi == null ? "" : statusi) {
            case Oferta.STATUSI_PRANUAR -> MSG_PRANUAR;
            case Oferta.STATUSI_REFUZUAR -> MSG_REFUZUAR;
            case Oferta.STATUSI_SKADUAR -> MSG_SKADUAR;
            default -> "Oferta nuk mund te ndryshohet tani. Provoni perseri.";
        };
    }

    /** All managers of the tenant (any manager can see and edit any offer). Never fails the request. */
    private void njofto(Oferta o, String statusi, String arsyeja) {

        try {
            List<Marresi> marresit = menaxheriRepository.findAll().stream()
                    .map(m -> new Marresi("menaxher", m.getId()))
                    .toList();

            if (marresit.isEmpty()) {
                return;
            }

            boolean pranuar = Oferta.STATUSI_PRANUAR.equals(statusi);
            klienti k = o.getKlienti();
            String emri = k == null
                    ? "Klienti"
                    : (nvl(k.getEmri()) + " " + nvl(k.getMbiemri())).trim();

            String mesazhi = emri + (pranuar ? " pranoi" : " refuzoi") + " ofertën #" + o.getId() + ".";
            if (arsyeja != null) {
                mesazhi += " Arsyeja: " + arsyeja;
            }

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("tipi", pranuar ? "oferta_pranuar" : "oferta_refuzuar");
            data.put("idOfertes", o.getId());
            data.put("idKlientit", k == null ? null : k.getId());
            data.put("url", k == null ? "/ofertat/" + o.getId() : "/klientet/" + k.getId());

            notificationService.dergo(
                    marresit,
                    pranuar ? "Oferta u pranua" : "Oferta u refuzua",
                    mesazhi,
                    data
            );

        } catch (Exception e) {
            log.warn("Could not notify managers about offer {}: {}", o.getId(), e.getMessage());
        }
    }

    private Oferta gjej(String token) {
        return ofertaRepository.findByLinkToken(token)
                .orElseThrow(() -> new ResourceNotFoundException(PublicOfertaPages.NOT_FOUND_MESSAGE));
    }

    private LocalDateTime tani() {
        return LocalDateTime.now(ora).withNano(0);
    }

    private String arsyeja(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String t = value.trim();

        if (t.length() > MAX_ARSYEJA) {
            throw new IllegalArgumentException(
                    "Arsyeja e refuzimit nuk mund te kaloje " + MAX_ARSYEJA + " karaktere.");
        }

        return t;
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
