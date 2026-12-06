package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

import com.example.moler.dto.Oferta.KrijoOfertenRequest;
import com.example.moler.dto.Oferta.NdryshoStatusinOfertesRequest;
import com.example.moler.dto.Oferta.OfertaResponse;
import com.example.moler.dto.Oferta.PerditesoOfertenRequest;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.OfertaRepository;
import com.example.moler.repository.ProjektiRepository;
import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.Oferta.KrijoLinkunRequest;
import com.example.moler.dto.Oferta.LinkuOfertesResponse;
import com.example.moler.publik.OfertaLinkuRegjistri;
import org.junit.jupiter.api.AfterEach;
import org.springframework.test.util.ReflectionTestUtils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;

class OfertaServiceTest {

    private final OfertaRepository ofertaRepository = mock(OfertaRepository.class);
    private final MenaxheriRepository menaxheriRepository = mock(MenaxheriRepository.class);
    private final KlientiService klientiService = mock(KlientiService.class);
    private final ProjektiRepository projektiRepository = mock(ProjektiRepository.class);

    private final OfertaLinkuRegjistri linkuRegjistri = mock(OfertaLinkuRegjistri.class);

    private final OfertaService service = new OfertaService(
            ofertaRepository, menaxheriRepository, klientiService, projektiRepository,
            linkuRegjistri, "https://moler.test/");

    @BeforeEach
    void setUp() {
        when(menaxheriRepository.findById(1L)).thenReturn(Optional.of(new menaxheri()));
        when(klientiService.findKlienti(2L)).thenReturn(new klienti());
        // saveAndFlush returns the entity it was given
        when(ofertaRepository.saveAndFlush(any(Oferta.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private KrijoOfertenRequest krijo(String pershkrimi) {
        return new KrijoOfertenRequest(
                2L, "Prishtine", new BigDecimal("150.5"), "Dhoma",
                pershkrimi, new BigDecimal("1200"), 18, null, null, null);
    }

    private PerditesoOfertenRequest perditeso(String pershkrimi) {
        return new PerditesoOfertenRequest(
                null, null, null, null, pershkrimi, null, null, null, null, null, null);
    }

    @Test
    void krijo_ruanDheKthenPershkrimin() {
        ArgumentCaptor<Oferta> saved = ArgumentCaptor.forClass(Oferta.class);

        OfertaResponse r = service.krijo(1L, krijo("  Lyerje e plote, dy shtresa  "));

        verify(ofertaRepository).saveAndFlush(saved.capture());
        assertEquals("Lyerje e plote, dy shtresa", saved.getValue().getPershkrimi());
        assertEquals("Lyerje e plote, dy shtresa", r.pershkrimi());
    }

    @Test
    void krijo_paPershkrim_eshteNull() {
        assertNull(service.krijo(1L, krijo(null)).pershkrimi());
        assertNull(service.krijo(1L, krijo("   ")).pershkrimi());
    }

    @Test
    void perditeso_pershkrimi() {
        Oferta o = new Oferta();
        o.setPershkrimi("i vjeter");
        when(ofertaRepository.findWithDetajetById(5L)).thenReturn(Optional.of(o));

        // null = unchanged
        assertEquals("i vjeter", service.perditeso(5L, perditeso(null)).pershkrimi());

        // new value
        assertEquals("i ri", service.perditeso(5L, perditeso("i ri")).pershkrimi());

        // empty string clears it
        assertNull(service.perditeso(5L, perditeso("")).pershkrimi());
        assertNull(o.getPershkrimi());
    }

    @Test
    void fshi_fshinOferten() {
        Oferta o = new Oferta();
        when(ofertaRepository.findById(5L)).thenReturn(Optional.of(o));

        service.fshi(5L);

        verify(ofertaRepository).delete(o);
    }

    @Test
    void fshi_ofertaNukEkziston_404() {
        when(ofertaRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.fshi(9L));
        verify(ofertaRepository, never()).delete(any(Oferta.class));
    }

    @Test
    void krijo_statusiDefaultDraft() {
        assertEquals("d", service.krijo(1L, krijo(null)).statusi());
    }

    @Test
    void krijo_statusiPranuar_400() {
        KrijoOfertenRequest r = new KrijoOfertenRequest(
                2L, "Prishtine", BigDecimal.ONE, null, null, BigDecimal.TEN, null, null, null, "a");

        assertThrows(IllegalArgumentException.class, () -> service.krijo(1L, r));
    }

    @Test
    void ndryshoStatusin_refuzuar_ruanArsyen_tjeterFshin() {
        Oferta o = new Oferta();
        when(ofertaRepository.findWithDetajetById(5L)).thenReturn(Optional.of(o));

        OfertaResponse r = service.ndryshoStatusin(5L,
                new NdryshoStatusinOfertesRequest("R", "  shume shtrenjte "));
        assertEquals("r", r.statusi());
        assertEquals("shume shtrenjte", r.pershkrimiAnulimit());

        r = service.ndryshoStatusin(5L, new NdryshoStatusinOfertesRequest("a", "injorohet"));
        assertEquals("a", r.statusi());
        assertNull(r.pershkrimiAnulimit());
    }

    @Test
    void ndryshoStatusin_statusiPavlefshem_400() {
        assertThrows(IllegalArgumentException.class,
                () -> service.ndryshoStatusin(5L, new NdryshoStatusinOfertesRequest("x", null)));
        verify(ofertaRepository, never()).saveAndFlush(any(Oferta.class));
    }

    // --- Public link ---

    private Oferta ofertaMeId(long id, String statusi) {
        Oferta o = new Oferta();
        ReflectionTestUtils.setField(o, "id", id);
        o.setStatusi(statusi);
        when(ofertaRepository.findWithDetajetById(id)).thenReturn(Optional.of(o));
        return o;
    }

    @AfterEach
    void pastroTenantin() {
        TenantContext.clear();
    }

    @Test
    void krijoLinkun_tokenIRi_draftBehetDerguar() {
        TenantContext.setTenantId(7L);
        Oferta o = ofertaMeId(5L, "d");

        LinkuOfertesResponse r = service.krijoLinkun(5L, null);

        assertNotNull(r.token());
        assertTrue(r.token().matches("[A-Za-z0-9_-]{43}"));
        assertEquals("https://moler.test/oferta/" + r.token(), r.url());
        assertEquals(r.url(), r.oferta().linkUrl());
        assertEquals("s", o.getStatusi());
        assertNotNull(o.getDataKrijimitLinkut());
        verify(linkuRegjistri).shto(r.token(), 7L, 5L);
    }

    @Test
    void krijoLinkun_idempotent_ktheTeNjejtinToken() {
        TenantContext.setTenantId(7L);
        Oferta o = ofertaMeId(5L, "a");
        o.setLinkToken("A".repeat(43));

        LinkuOfertesResponse r = service.krijoLinkun(5L, new KrijoLinkunRequest(false));

        assertEquals("A".repeat(43), r.token());
        assertEquals("a", o.getStatusi()); // a/r/e keep their status
        verify(linkuRegjistri, never()).shto(any(), anyLong(), anyLong());
        verify(linkuRegjistri).sigurohu("A".repeat(43), 7L, 5L);
    }

    @Test
    void krijoLinkun_rigjenero_tokenIRi_iVjetriFshihet() {
        TenantContext.setTenantId(7L);
        Oferta o = ofertaMeId(5L, "s");
        o.setLinkToken("A".repeat(43));

        LinkuOfertesResponse r = service.krijoLinkun(5L, new KrijoLinkunRequest(true));

        assertNotEquals("A".repeat(43), r.token());
        verify(linkuRegjistri).shto(r.token(), 7L, 5L);
        // no transaction in this test: runs right away
        verify(linkuRegjistri).fshi("A".repeat(43));
    }
}
