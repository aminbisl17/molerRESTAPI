package com.example.moler.configuration;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import org.springframework.http.HttpMethod;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.example.moler.authentication.JwtAuthFilter;
import com.example.moler.authentication.TenantFilter;
import com.example.moler.publik.PublicRateLimitFilter;

@Configuration
public class SecurityConfig {

    private final UserDetailsService menaxheriDetailsService;
    private final UserDetailsService puntoriDetailsService;

    public SecurityConfig(
            @Qualifier("menaxheriDetailsService")
            UserDetailsService menaxheriDetailsService,

            @Qualifier("puntoriDetailsService")
            UserDetailsService puntoriDetailsService
    ) {
        this.menaxheriDetailsService = menaxheriDetailsService;
        this.puntoriDetailsService = puntoriDetailsService;
    }

    // --------------------------------------------------
    // FILTER REGISTRATION
    // --------------------------------------------------

    @Bean
    public FilterRegistrationBean<TenantFilter> tenantReg(
            TenantFilter filter
    ) {
        FilterRegistrationBean<TenantFilter> registration =
                new FilterRegistrationBean<>(filter);

        registration.setEnabled(false);

        return registration;
    }

    @Bean
    public FilterRegistrationBean<JwtAuthFilter> jwtReg(
            JwtAuthFilter filter
    ) {
        FilterRegistrationBean<JwtAuthFilter> registration =
                new FilterRegistrationBean<>(filter);

        registration.setEnabled(false);

        return registration;
    }

    @Bean
    public FilterRegistrationBean<PublicRateLimitFilter> publicRateLimitReg(
            PublicRateLimitFilter filter
    ) {
        FilterRegistrationBean<PublicRateLimitFilter> registration =
                new FilterRegistrationBean<>(filter);

        registration.setEnabled(false);

        return registration;
    }

    // --------------------------------------------------
    // PASSWORD ENCODER
    // --------------------------------------------------

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // --------------------------------------------------
    // MENAXHER AUTHENTICATION MANAGER
    // --------------------------------------------------

    @Primary
    @Bean("menaxheriAuthManager")
    public AuthenticationManager menaxheriAuthManager() {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(menaxheriDetailsService);

        provider.setPasswordEncoder(passwordEncoder());

        return new ProviderManager(provider);
    }

    // --------------------------------------------------
    // PUNTOR AUTHENTICATION MANAGER
    // --------------------------------------------------

    @Bean("puntoriAuthManager")
    public AuthenticationManager puntoriAuthManager() {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(puntoriDetailsService);

        provider.setPasswordEncoder(passwordEncoder());

        return new ProviderManager(provider);
    }

    // --------------------------------------------------
    // SECURITY FILTER CHAIN
    // --------------------------------------------------

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthFilter jwtAuthFilter,
            TenantFilter tenantFilter,
            PublicRateLimitFilter publicRateLimitFilter
    ) throws Exception {

        http
            .cors(cors -> {})
            .csrf(csrf -> csrf.disable())

            .authorizeHttpRequests(auth -> auth

                // OPTIONS
                .requestMatchers(
                        HttpMethod.OPTIONS, "/**"
                ).permitAll()

                // PUBLIC ENDPOINTS
         .requestMatchers(
        "/auth/**",

        // PUNTOR AUTH
        "/puntori/login",

        // PUBLIC OFFER LINK (client, no account): the token resolves the tenant
        "/oferta/*",
        "/public/oferta/**",

        // WhatsApp Cloud API webhook (Meta): checked with the verify token
        "/webhooks/whatsapp",

        // Spring's error page: unhandled exceptions are forwarded here without
        // the JWT auth, so without this every 500 would show up as 403
        "/error"
).permitAll()

                // COMPANY ENDPOINTS (company token from /auth/company/login)
                .requestMatchers(HttpMethod.POST, "/menaxheri/register").hasRole("COMPANY")
                .requestMatchers("/company/**").hasRole("COMPANY")

                // MENAXHER ENDPOINTS
                .requestMatchers(
                        "/menaxheri/data",
                        "/menaxheri/update",
                        "/menaxheri/dashboard",
                        "/menaxheri/raporti-financiar",
                        "/notifications/**",
                        "/menaxheri/puntori/**",
                        "/projekti/**",
                        "/klienti/**",
                        "/ofertat",
                        "/ofertat/**",
                        "/pagesat",
                        "/pagesat/**",
                        "/borxhet",
                        "/borxhet/**"
                ).hasRole("MENAXHER")

                // PUNTOR ENDPOINTS
                .requestMatchers(
                        "/puntori/**"
                ).hasRole("PUNTOR")

                // Editing attendance (/prezenca/{id}, /v, /c) is manager-only
                .requestMatchers(HttpMethod.PATCH, "/prezenca/**").hasRole("MENAXHER")

                // Listing attendance is manager-only
                .requestMatchers(HttpMethod.GET,
                        "/prezenca",
                        "/prezenca/nv",
                        "/prezenca/raporti-mujor",
                        "/prezenca/raporti-puntoreve"
                ).hasRole("MENAXHER")

                .requestMatchers("/prezenca/**").hasAnyRole("PUNTOR", "MENAXHER")

                .requestMatchers("/push-token").hasAnyRole("PUNTOR", "MENAXHER")

                // Own account: change phone number with an OTP code (OtpController)
                .requestMatchers("/llogaria/**").hasAnyRole("PUNTOR", "MENAXHER")

                .requestMatchers("/njoftimet", "/njoftimet/**").hasAnyRole("PUNTOR", "MENAXHER")

                // Requests: both roles; approve / decline is checked as manager-only in KerkesaController
                .requestMatchers("/kerkesat", "/kerkesat/**").hasAnyRole("PUNTOR", "MENAXHER")
                // EVERYTHING ELSE
                .anyRequest().authenticated()
            )

            .sessionManagement(sess ->
                    sess.sessionCreationPolicy(
                            SessionCreationPolicy.STATELESS
                    )
            )

            .addFilterBefore(
                    jwtAuthFilter,
                    UsernamePasswordAuthenticationFilter.class
            )

            .addFilterBefore(
                    tenantFilter,
                    JwtAuthFilter.class
            )

            // Per-IP limit on the public offer link, before the tenant lookup
            .addFilterBefore(
                    publicRateLimitFilter,
                    TenantFilter.class
            );

        return http.build();
    }
}
