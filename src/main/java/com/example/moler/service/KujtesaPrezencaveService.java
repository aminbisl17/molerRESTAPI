package com.example.moler.service;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.Notification.Marresi;
import com.example.moler.dto.TenantInfo;
import com.example.moler.repository.PrezencaPuntoreveRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Every evening (20:00 Kosovo time) reminds each manager who still has attendance waiting
 * for verification on one of their projects. Runs for every active company, one at a time;
 * a problem in one company never stops the others.
 */
@Service
public class KujtesaPrezencaveService {

    static final String TITULLI = "Pjesëmarrje të paverifikuara";
    static final String MESAZHI = "Keni pjesëmarrje të paverifikuara të punëtorëve, verifiko tani.";

    private static final Logger log = LoggerFactory.getLogger(KujtesaPrezencaveService.class);

    private final TenantService tenantService;
    private final PrezencaPuntoreveRepository prezencaRepository;
    private final NotificationService notificationService;

    public KujtesaPrezencaveService(
            TenantService tenantService,
            PrezencaPuntoreveRepository prezencaRepository,
            NotificationService notificationService
    ) {
        this.tenantService = tenantService;
        this.prezencaRepository = prezencaRepository;
        this.notificationService = notificationService;
    }

    // "-" in app.kujtesa-prezencave.cron turns the job off
    @Scheduled(cron = "${app.kujtesa-prezencave.cron:0 0 20 * * *}", zone = "Europe/Skopje")
    public void kujtoMenaxheret() {
        List<TenantInfo> tenantet;
        try {
            tenantet = tenantService.findActive();
        } catch (Exception e) {
            log.warn("Attendance reminder: could not read tenants: {}", e.getMessage());
            return;
        }

        for (TenantInfo t : tenantet) {
            try {
                int derguar = kujtoNeTenant(t);
                if (derguar > 0) {
                    log.info("Attendance reminder: {} manager(s) in {}", derguar, t.schemaName());
                }
            } catch (Exception e) {
                log.warn("Attendance reminder failed for {}: {}", t.schemaName(), e.getMessage());
            }
        }
    }

    /** Sends the reminder in one company; returns how many managers got it. */
    int kujtoNeTenant(TenantInfo t) {
        TenantContext.setTenant(t.schemaName());
        TenantContext.setTenantId(t.id());
        TenantContext.setTenantKey(t.tenantKey());
        TenantContext.setTenantName(t.name());
        TenantContext.setTvshEnabled(t.tvshEnabled());
        TenantContext.setPayrollEnabled(t.payrollEnabled());
        try {
            List<Marresi> menaxheret = prezencaRepository.findMenaxheriIdsMePaVerifikuara()
                    .stream()
                    .map(Marresi::menaxher)
                    .toList();

            if (menaxheret.isEmpty()) {
                return 0;
            }

            // url: older apps that don't know the type still open the verify page
            notificationService.dergo(
                    menaxheret,
                    TITULLI,
                    MESAZHI,
                    Map.of("tipi", "prezenca_kujtese", "url", "/pjesemarrjet")
            );
            return menaxheret.size();
        } finally {
            TenantContext.clear();
        }
    }
}
