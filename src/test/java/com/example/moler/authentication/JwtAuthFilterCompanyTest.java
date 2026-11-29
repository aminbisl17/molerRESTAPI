package com.example.moler.authentication;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;

import com.example.moler.configuration.TenantContext;
import com.example.moler.service.TenantService;

/** Company tokens become ROLE_COMPANY only for their own tenant. */
class JwtAuthFilterCompanyTest {

    private final JwtUtil jwtUtil =
            new JwtUtil("test-secret-key-that-is-at-least-32-bytes-long!!");

    private final TenantService tenantService = mock(TenantService.class);

    private final JwtAuthFilter filter = new JwtAuthFilter(
            jwtUtil,
            mock(UserDetailsService.class),
            mock(UserDetailsService.class),
            tenantService
    );

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(7L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletResponse run(String token, MockFilterChain chain) throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/menaxheri/register");
        request.setServletPath("/menaxheri/register");
        request.addHeader("Authorization", "Bearer " + token);

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void companyTokenForOwnTenantGetsCompanyRole() throws Exception {
        when(tenantService.companyOwnsTenant(3L, 7L)).thenReturn(true);

        Authentication[] seen = new Authentication[1];
        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                seen[0] = SecurityContextHolder.getContext().getAuthentication();
            }
        };

        MockHttpServletResponse response =
                run(jwtUtil.generateCompanyToken(3L, "endrit", 7L), chain);

        assertEquals(200, response.getStatus());
        assertNotNull(seen[0]);
        assertEquals("endrit", seen[0].getPrincipal());
        assertEquals(3L, seen[0].getDetails());
        assertTrue(seen[0].getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_COMPANY")));
    }

    @Test
    void companyTokenForOtherTenantIsRejected() throws Exception {
        MockFilterChain chain = new MockFilterChain();

        MockHttpServletResponse response =
                run(jwtUtil.generateCompanyToken(3L, "endrit", 99L), chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest(), "request must not continue");
        verify(tenantService, never()).companyOwnsTenant(any(), any());
    }

    @Test
    void deletedOrForeignCompanyIsRejected() throws Exception {
        when(tenantService.companyOwnsTenant(3L, 7L)).thenReturn(false);
        MockFilterChain chain = new MockFilterChain();

        MockHttpServletResponse response =
                run(jwtUtil.generateCompanyToken(3L, "endrit", 7L), chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void managerTokenIsNotACompanyToken() {
        String managerToken = jwtUtil.generateToken(1L, "m", "ROLE_MENAXHER", 7L);

        assertFalse(jwtUtil.validateCompanyToken(managerToken));
        assertTrue(jwtUtil.validateToken(managerToken));
        assertFalse(jwtUtil.validateToken(jwtUtil.generateCompanyToken(3L, "endrit", 7L)));
    }
}
