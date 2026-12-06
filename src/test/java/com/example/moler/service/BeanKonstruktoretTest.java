package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

import com.example.moler.publik.PublicRateLimitFilter;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.OfertaRepository;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Beans with an extra (test) constructor must still be creatable by Spring.
 * v0.2.22 failed at startup: OfertaPdfService had two constructors and no @Autowired.
 */
class BeanKonstruktoretTest {

    @Test
    void springKrijonBeanetMeDyKonstruktore() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.registerBean(OfertaRepository.class, () -> mock(OfertaRepository.class));
            ctx.registerBean(MenaxheriRepository.class, () -> mock(MenaxheriRepository.class));
            ctx.registerBean(NotificationService.class, () -> mock(NotificationService.class));
            ctx.registerBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class));

            ctx.register(OfertaPdfService.class, PublicOfertaService.class, PublicRateLimitFilter.class);
            ctx.refresh();

            assertNotNull(ctx.getBean(OfertaPdfService.class));
            assertNotNull(ctx.getBean(PublicOfertaService.class));
            assertNotNull(ctx.getBean(PublicRateLimitFilter.class));
        }
    }
}
