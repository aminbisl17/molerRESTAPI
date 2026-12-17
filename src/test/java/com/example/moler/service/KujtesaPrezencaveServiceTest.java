package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.Notification.Marresi;
import com.example.moler.dto.TenantInfo;
import com.example.moler.repository.PrezencaPuntoreveRepository;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

class KujtesaPrezencaveServiceTest {

    private final TenantService tenantService = mock(TenantService.class);
    private final PrezencaPuntoreveRepository repo = mock(PrezencaPuntoreveRepository.class);
    private final NotificationService njoftimet = mock(NotificationService.class);
    private final KujtesaPrezencaveService kujtesa = new KujtesaPrezencaveService(tenantService, repo, njoftimet);

    private static TenantInfo tenant(long id, String schema) {
        return new TenantInfo(id, "t" + id, schema, "Kompania " + id, true, null, false, false);
    }

    @Test
    void dergonVetemMenaxhereveMePaVerifikuaraNeTenantinESakte() {
        when(tenantService.findActive()).thenReturn(List.of(tenant(1, "a_schema"), tenant(2, "b_schema")));
        AtomicReference<String> skemaGjateDergimit = new AtomicReference<>();
        when(repo.findMenaxheriIdsMePaVerifikuara()).thenAnswer(inv ->
                "a_schema".equals(TenantContext.getTenant()) ? List.of(5L, 7L) : List.of());
        doAnswer(inv -> {
            skemaGjateDergimit.set(TenantContext.getTenant());
            return null;
        }).when(njoftimet).dergo(anyList(), anyString(), anyString(), anyMap());

        kujtesa.kujtoMenaxheret();

        verify(njoftimet, times(1)).dergo(
                eq(List.of(Marresi.menaxher(5L), Marresi.menaxher(7L))),
                eq(KujtesaPrezencaveService.TITULLI),
                eq(KujtesaPrezencaveService.MESAZHI),
                eq(Map.of("tipi", "prezenca_kujtese", "url", "/pjesemarrjet")));
        assertEquals("a_schema", skemaGjateDergimit.get());
        assertNull(TenantContext.getTenant(), "tenant must be cleared after the job");
    }

    @Test
    void njeKompaniMeGabimNukNdalTeTjerat() {
        when(tenantService.findActive()).thenReturn(List.of(tenant(1, "a_schema"), tenant(2, "b_schema")));
        when(repo.findMenaxheriIdsMePaVerifikuara()).thenAnswer(inv -> {
            if ("a_schema".equals(TenantContext.getTenant())) throw new RuntimeException("db down");
            return List.of(3L);
        });

        kujtesa.kujtoMenaxheret();

        verify(njoftimet).dergo(eq(List.of(Marresi.menaxher(3L))), anyString(), anyString(), anyMap());
        assertNull(TenantContext.getTenant());
    }
}
