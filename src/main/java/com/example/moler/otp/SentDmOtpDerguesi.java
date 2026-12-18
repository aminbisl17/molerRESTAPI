package com.example.moler.otp;

import com.example.moler.exception.DergimiDeshtoiException;

import dm.sent.client.SentClient;
import dm.sent.client.okhttp.SentOkHttpClient;
import dm.sent.core.JsonValue;
import dm.sent.models.messages.MessageSendParams;
import dm.sent.models.templates.TemplateRef;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Sends OTP codes through Sent.dm (SDK dm.sent:sent-java) with a template that has an "otp" parameter.
 * Config: app.sent.api-key (SENT_DM_API_KEY), app.otp.template-slug, app.otp.kanali.
 * The client is created on first use, so the app starts without a key; sending without one -> 503.
 */
@Component
public class SentDmOtpDerguesi implements OtpDerguesi {

    private static final Logger log = LoggerFactory.getLogger(SentDmOtpDerguesi.class);

    private final String apiKey;
    private final String templateSlug;
    private final String kanali;

    private volatile SentClient klienti;

    public SentDmOtpDerguesi(
            @Value("${app.sent.api-key:}") String apiKey,
            @Value("${app.otp.template-slug:kodi_i_verifikimit_whatsapp}") String templateSlug,
            @Value("${app.otp.kanali:sent}") String kanali
    ) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.templateSlug = templateSlug;
        this.kanali = kanali == null ? "" : kanali.trim();
    }

    @Override
    public void dergo(String numriTelefonit, String kodi) {
        if (apiKey.isEmpty()) {
            log.error("SENT_DM_API_KEY is not set: OTP code not sent");
            throw new DergimiDeshtoiException("Shërbimi i dërgimit të kodit nuk është i disponueshëm.");
        }

        try {
            klienti().messages().send(parametrat(numriTelefonit, kodi));
        } catch (RuntimeException e) {
            // Don't log the code or the full number
            log.error("Sent.dm: OTP code could not be sent to ...{}: {}",
                    numriTelefonit.substring(Math.max(0, numriTelefonit.length() - 3)), e.toString());
            throw new DergimiDeshtoiException("Kodi nuk u dërgua. Provoni përsëri më vonë.", e);
        }
    }

    MessageSendParams parametrat(String numriTelefonit, String kodi) {
        MessageSendParams.Builder builder = MessageSendParams.builder()
                .template(TemplateRef.builder()
                        .slug(templateSlug)
                        .parameters(TemplateRef.Parameters.builder()
                                .putAdditionalProperty("otp", JsonValue.from(kodi))
                                .build())
                        .build())
                .addTo(numriTelefonit);

        if (!kanali.isEmpty()) {
            builder.addChannel(kanali);
        }

        return builder.build();
    }

    private SentClient klienti() {
        SentClient k = klienti;
        if (k == null) {
            synchronized (this) {
                k = klienti;
                if (k == null) {
                    k = SentOkHttpClient.builder()
                            .apiKey(apiKey)
                            .timeout(Duration.ofSeconds(15))
                            .maxRetries(1)
                            .build();
                    klienti = k;
                }
            }
        }
        return k;
    }
}
