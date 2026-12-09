package com.example.moler.authentication;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.TenantInfo;
import com.example.moler.publik.PublicOfertaPages;
import com.example.moler.publik.PublicOfertaPaths;
import com.example.moler.service.TenantService;

@Component
public class TenantFilter extends OncePerRequestFilter {

    private final TenantService tenantService;

    public TenantFilter(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {

        String path = request.getRequestURI();

        return path.startsWith("/actuator")
                || path.startsWith("/auth/company/enrollment/verify")
                || path.startsWith("/auth/company/register") // creates the tenant
                || path.startsWith("/auth/company/login")    // tenant comes from the account
                || path.startsWith("/webhooks/whatsapp")     // Meta webhook, no tenant
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain)
            throws ServletException, IOException {

        TenantInfo tenant;

        // Public offer link: the token in the path decides the tenant.
        // Unknown token or inactive tenant -> the same 404 (reveals nothing).
        if (PublicOfertaPaths.isPublic(request.getRequestURI())) {

            String path = request.getRequestURI();
            String token = PublicOfertaPaths.token(path);

            try {
                tenant = token == null ? null : tenantService.findByOfertaLinkToken(token);
            } catch (Exception e) {
                tenant = null;
            }

            if (tenant == null || !tenant.active()) {
                PublicOfertaPages.writeNotFound(response, PublicOfertaPaths.isHtml(path));
                return;
            }

            runWithTenant(tenant, request, response, chain);
            return;
        }

        try {

            String tenantKey = request.getHeader("X-Tenant-ID");

            if (tenantKey != null && !tenantKey.isBlank()) {

                tenant = tenantService.findByKey(tenantKey);

            } else {

                String origin = request.getHeader("Origin");

                if (origin == null || origin.isBlank()) {
                    response.sendError(
                            HttpServletResponse.SC_BAD_REQUEST,
                            "Missing tenant information"
                    );
                    return;
                }

                String host;

                try {
                    host = new URI(origin).getHost();
                } catch (URISyntaxException | IllegalArgumentException e) {
                    response.sendError(
                            HttpServletResponse.SC_BAD_REQUEST,
                            "Invalid origin"
                    );
                    return;
                }

                if (host == null || host.isBlank()) {
                    response.sendError(
                            HttpServletResponse.SC_BAD_REQUEST,
                            "Invalid domain"
                    );
                    return;
                }

                host = host.toLowerCase(Locale.ROOT);

                tenant = tenantService.findByDomain(host);
            }

            if (tenant == null || !tenant.active()) {
                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Tenant is inactive or unavailable"
                );
                return;
            }

        } catch (Exception e) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Unknown tenant"
            );
            return;
        }

        runWithTenant(tenant, request, response, chain);
    }

    private void runWithTenant(
            TenantInfo tenant,
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain)
            throws ServletException, IOException {

        try {

            TenantContext.setTenant(tenant.schemaName());
            TenantContext.setTenantId(tenant.id());
            TenantContext.setTenantKey(tenant.tenantKey());
            TenantContext.setTenantName(tenant.name());
            TenantContext.setTvshEnabled(tenant.tvshEnabled());
            TenantContext.setPayrollEnabled(tenant.payrollEnabled());

            chain.doFilter(request, response);

        } finally {
            TenantContext.clear();
        }
    }
}