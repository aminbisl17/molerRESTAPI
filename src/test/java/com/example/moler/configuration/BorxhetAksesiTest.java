package com.example.moler.configuration;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.dto.TenantInfo;
import com.example.moler.service.BorxhiService;
import com.example.moler.service.MenaxheriDetailsService;
import com.example.moler.service.PuntoriDetailsService;
import com.example.moler.service.TenantService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;

/** /borxhet through the real security chain with real tokens: managers only. No database. */
@SpringBootTest(properties = {
        "SPRING_DATASOURCE_URL=jdbc:sqlserver://localhost:1;databaseName=test;loginTimeout=1",
        "SPRING_DATASOURCE_USERNAME=test",
        "SPRING_DATASOURCE_PASSWORD=test",
        "SECRET_KEY=test-only-secret-key-0123456789abcdef0123456789abcdef",
        "spring.jpa.database-platform=org.hibernate.dialect.SQLServerDialect",
        "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false"
})
class BorxhetAksesiTest {

    @Autowired WebApplicationContext context;
    @Autowired JwtUtil jwtUtil;
    @MockitoBean TenantService tenantService;
    @MockitoBean MenaxheriDetailsService menaxheriDetailsService;
    @MockitoBean PuntoriDetailsService puntoriDetailsService;
    @MockitoBean BorxhiService borxhiService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(tenantService.findByKey("k")).thenReturn(
                new TenantInfo(1L, "k", "test_x", "Test", true, null, false, false));
        when(menaxheriDetailsService.loadUserByUsername("m"))
                .thenReturn(User.withUsername("m").password("x").roles("MENAXHER").build());
        when(puntoriDetailsService.loadUserByUsername("p"))
                .thenReturn(User.withUsername("p").password("x").roles("PUNTOR").build());
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String token(String username, String role) {
        return "Bearer " + jwtUtil.generateToken(5L, username, role, 1L);
    }

    @Test
    void manager_allowed_worker_forbidden() throws Exception {
        for (String path : new String[]{"/borxhet", "/borxhet/1", "/borxhet/puntori/5"}) {
            mvc.perform(get(path).header("X-Tenant-ID", "k").header("Authorization", token("m", "ROLE_MENAXHER")))
                    .andExpect(status().isOk());
            // also for the worker's own id
            mvc.perform(get(path).header("X-Tenant-ID", "k").header("Authorization", token("p", "ROLE_PUNTOR")))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(delete("/borxhet/1").header("X-Tenant-ID", "k").header("Authorization", token("p", "ROLE_PUNTOR")))
                .andExpect(status().isForbidden());
    }

    /** New companies get the table: registerCompany runs TenantPatches.sql after the template. */
    @Test
    void newTenants_getTheTable() throws Exception {
        String sql = new ClassPathResource("db/TenantPatches.sql").getContentAsString(StandardCharsets.UTF_8)
                + new ClassPathResource("db/TenantTemplate.sql").getContentAsString(StandardCharsets.UTF_8);
        assertTrue(sql.contains("CREATE TABLE [{{SCHEMA}}].[borxhet]"));
    }
}
