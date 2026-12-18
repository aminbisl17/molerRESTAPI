package com.example.moler.otp;

import static org.junit.jupiter.api.Assertions.*;

import com.example.moler.exception.DergimiDeshtoiException;

import com.fasterxml.jackson.databind.JsonNode;

import dm.sent.client.okhttp.SentOkHttpClient;
import dm.sent.core.ObjectMappers;

import org.junit.jupiter.api.Test;

/** No network: checks the request body and that the SDK works with Spring Boot's Jackson / Kotlin versions. */
class SentDmOtpDerguesiTest {

    @Test
    void parametrat_templateMeOtpDheNumrin() throws Exception {
        SentDmOtpDerguesi d = new SentDmOtpDerguesi("x", "kodi_i_verifikimit_whatsapp", "sent");

        JsonNode body = ObjectMappers.jsonMapper()
                .valueToTree(d.parametrat("+38345380871", "123456")._body());

        assertEquals("kodi_i_verifikimit_whatsapp", body.at("/template/slug").asText());
        assertEquals("123456", body.at("/template/parameters/otp").asText());
        assertEquals("+38345380871", body.at("/to/0").asText());
        assertEquals("sent", body.at("/channel/0").asText());
    }

    @Test
    void parametrat_paKanal() {
        SentDmOtpDerguesi d = new SentDmOtpDerguesi("x", "t", "");

        JsonNode body = ObjectMappers.jsonMapper()
                .valueToTree(d.parametrat("+38345380871", "123456")._body());

        assertTrue(body.at("/channel").isMissingNode() || body.at("/channel").isNull());
    }

    @Test
    void klientiKrijohet() {
        // Fails here if the SDK's Jackson / Kotlin / OkHttp checks reject the versions on the classpath
        assertNotNull(SentOkHttpClient.builder().apiKey("x").build());
    }

    @Test
    void paCelesin_503() {
        SentDmOtpDerguesi d = new SentDmOtpDerguesi("", "t", "sent");

        assertThrows(DergimiDeshtoiException.class, () -> d.dergo("+38345380871", "123456"));
    }
}
