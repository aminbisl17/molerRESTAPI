package com.example.moler.authentication;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.TenantInfo;
import com.example.moler.service.TenantService;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

class TenantFilterPublicTest {

    private static final String TOKEN_A = "a".repeat(43);
    private static final String TOKEN_B = "b".repeat(43);

    private final TenantService tenantService = mock(TenantService.class);
    private final TenantFilter filter = new TenantFilter(tenantService);

    private TenantInfo tenant(long id, String schema, boolean active) {
        return new TenantInfo(id, "t" + id, schema, "Kompania " + id, active, null, false, false);
    }

    @Test
    void tokeniCaktonTenantin_injoronXTenantId() throws Exception {
        when(tenantService.findByOfertaLinkToken(TOKEN_A)).thenReturn(tenant(1, "tenant_a", true));

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/public/oferta/" + TOKEN_A);
        req.setRequestURI("/public/oferta/" + TOKEN_A);
        // a header pointing to another tenant must not matter
        req.addHeader("X-Tenant-ID", "t2");

        AtomicReference<String> schema = new AtomicReference<>();
        filter.doFilter(req, new MockHttpServletResponse(),
                (rq, rs) -> schema.set(TenantContext.getTenant()));

        assertEquals("tenant_a", schema.get());
        verify(tenantService, never()).findByKey(any());
        assertNull(TenantContext.getTenant()); // cleared after
    }

    @Test
    void tokenIPanjohur_404_paZinxhir() throws Exception {
        when(tenantService.findByOfertaLinkToken(TOKEN_B)).thenReturn(null);

        for (String path : new String[] {"/public/oferta/" + TOKEN_B, "/oferta/" + TOKEN_B, "/oferta/shkurt",
                "/public/oferta/" + TOKEN_B + "/pdf"}) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", path);
            req.setRequestURI(path);
            MockHttpServletResponse res = new MockHttpServletResponse();

            filter.doFilter(req, res, (rq, rs) -> fail("chain must not run"));

            assertEquals(404, res.getStatus(), path);
            assertEquals("no-referrer", res.getHeader("Referrer-Policy"));
        }
    }

    @Test
    void tenantJoAktiv_404() throws Exception {
        when(tenantService.findByOfertaLinkToken(TOKEN_A)).thenReturn(tenant(1, "tenant_a", false));

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/public/oferta/" + TOKEN_A + "/prano");
        req.setRequestURI("/public/oferta/" + TOKEN_A + "/prano");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, (rq, rs) -> fail("chain must not run"));

        assertEquals(404, res.getStatus());
        assertTrue(res.getContentType().startsWith("application/json"));
    }

    @Test
    void pdf_tokeniCaktonTenantin() throws Exception {
        when(tenantService.findByOfertaLinkToken(TOKEN_A)).thenReturn(tenant(1, "tenant_a", true));

        String path = "/public/oferta/" + TOKEN_A + "/pdf";
        MockHttpServletRequest req = new MockHttpServletRequest("GET", path);
        req.setRequestURI(path);
        req.addHeader("X-Tenant-ID", "t2");

        AtomicReference<String> schema = new AtomicReference<>();
        filter.doFilter(req, new MockHttpServletResponse(),
                (rq, rs) -> schema.set(TenantContext.getTenant()));

        assertEquals("tenant_a", schema.get());
    }
}
