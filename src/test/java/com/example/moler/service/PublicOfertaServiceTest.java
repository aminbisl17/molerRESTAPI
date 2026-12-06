package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.example.moler.dto.Oferta.PublicOfertaResponse;
import com.example.moler.exception.KonfliktException;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.OfertaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class PublicOfertaServiceTest {

    private static final String TOKEN = "x".repeat(43);
    private static final ZoneId ZONA = ZoneId.of("Europe/Skopje");
    private static final LocalDateTime TANI = LocalDateTime.of(2026, 12, 6, 12, 0);

    private final OfertaRepository repo = mock(OfertaRepository.class);
    private final MenaxheriRepository menaxheriRepo = mock(MenaxheriRepository.class);
    private final NotificationService njoftimet = mock(NotificationService.class);

    private final PublicOfertaService service = new PublicOfertaService(
            repo, menaxheriRepo, njoftimet, mock(PlatformTransactionManager.class),
            Clock.fixed(TANI.atZone(ZONA).toInstant(), ZONA));

    private Oferta oferta(String statusi) {
        Oferta o = new Oferta();
        ReflectionTestUtils.setField(o, "id", 5L);
        o.setStatusi(statusi);
        o.setLokacioni("Prishtine");
        o.setSiperfaqja(new BigDecimal("150.50"));
        o.setPagesa(new BigDecimal("2500.00"));
        o.setTvsh(18);
        o.setLinkToken(TOKEN);
        o.setPershkrimi("<script>x</script>");

        klienti k = new klienti();
        k.setId(2L);
        k.setEmri("Arta");
        k.setMbiemri("Krasniqi");
        k.setNumriITelefonit("+38344111222");
        o.setKlienti(k);

        menaxheri m = new menaxheri();
        m.setId(3L);
        m.setEmri("Endrit");
        m.setMbiemri("Berisha");
        m.setNumriTelefonit("+38344999888");
        o.setMenaxheri(m);
        return o;
    }

    @BeforeEach
    void setUp() {
        menaxheri m1 = new menaxheri();
        m1.setId(3L);
        menaxheri m2 = new menaxheri();
        m2.setId(4L);
        when(menaxheriRepo.findAll()).thenReturn(List.of(m1, m2));
    }

    @Test
    void publicJson_vetemFushatELejuara() {
        List<String> fushat = Arrays.stream(PublicOfertaResponse.class.getRecordComponents())
                .map(RecordComponent::getName).toList();

        assertEquals(List.of("id", "lokacioni", "siperfaqja", "ambienti", "pershkrimi", "pagesa",
                "tvsh", "tvshShuma", "totali", "statusi", "dataKrijimit", "dataSkadimit",
                "dataPranimit", "dataAnulimit", "pershkrimiAnulimit", "klienti", "kompania",
                "menaxheri"), fushat);

        assertEquals(List.of("emri", "mbiemri"), Arrays.stream(
                PublicOfertaResponse.Klienti.class.getRecordComponents()).map(RecordComponent::getName).toList());
    }

    @Test
    void merr_llogaritTvsh_dheShenonShikimin() {
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(oferta("s")));

        PublicOfertaResponse r = service.merr(TOKEN);

        assertEquals(new BigDecimal("450.00"), r.tvshShuma());
        assertEquals(new BigDecimal("2950.00"), r.totali());
        assertEquals("Arta", r.klienti().emri());
        assertEquals("+38344999888", r.menaxheri().numriITelefonit());
        verify(repo).shenoShikimin(5L, TANI);
        verify(repo).markoSkaduar(5L, TANI);
    }

    @Test
    void merr_paTvsh_shumaZero() {
        Oferta o = oferta("s");
        o.setTvsh(null);
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(o));

        PublicOfertaResponse r = service.merr(TOKEN);

        assertEquals(0, r.tvshShuma().signum());
        assertEquals(new BigDecimal("2500.00"), r.totali());
    }

    @Test
    void tokenIGabuar_404() {
        when(repo.findByLinkToken(any())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.merr(TOKEN));
        assertThrows(ResourceNotFoundException.class, () -> service.prano(TOKEN));
        assertFalse(service.ekziston(TOKEN));
    }

    @Test
    @SuppressWarnings("unchecked")
    void prano_sukses_njoftonMenaxheret() {
        Oferta pas = oferta("a");
        pas.setPershkrimi(null);
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(oferta("s")), Optional.of(pas));
        when(repo.pergjigjuNeLink(5L, "a", null, TANI)).thenReturn(1);

        PublicOfertaResponse r = service.prano(TOKEN);

        assertEquals("a", r.statusi());

        ArgumentCaptor<Map<String, Object>> data = ArgumentCaptor.forClass(Map.class);
        verify(njoftimet).dergo(argThat(l -> l.size() == 2), eq("Oferta u pranua"),
                eq("Arta Krasniqi pranoi ofertën #5."), data.capture());
        assertEquals("oferta_pranuar", data.getValue().get("tipi"));
        assertEquals(5L, data.getValue().get("idOfertes"));
        assertEquals(2L, data.getValue().get("idKlientit"));
        assertEquals("/klientet/2", data.getValue().get("url"));
    }

    @Test
    void refuzo_meArsye() {
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(oferta("s")), Optional.of(oferta("r")));
        when(repo.pergjigjuNeLink(5L, "r", "Shume shtrenjte", TANI)).thenReturn(1);

        service.refuzo(TOKEN, "  Shume shtrenjte  ");

        verify(njoftimet).dergo(anyList(), eq("Oferta u refuzua"),
                eq("Arta Krasniqi refuzoi ofertën #5. Arsyeja: Shume shtrenjte"), anyMap());
    }

    @Test
    void refuzo_arsyejaBoshe_null_dheShumeEGjate_400() {
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(oferta("s")));
        when(repo.pergjigjuNeLink(5L, "r", null, TANI)).thenReturn(1);

        service.refuzo(TOKEN, "   ");
        verify(repo).pergjigjuNeLink(5L, "r", null, TANI);

        assertThrows(IllegalArgumentException.class, () -> service.refuzo(TOKEN, "x".repeat(256)));
    }

    @Test
    void pranuarTashme_409_paNjoftim() {
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(oferta("a")));
        when(repo.pergjigjuNeLink(anyLong(), any(), any(), any())).thenReturn(0);

        KonfliktException e = assertThrows(KonfliktException.class, () -> service.refuzo(TOKEN, null));
        assertEquals("Kjo ofertë është pranuar tashmë.", e.getMessage());

        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(oferta("r")));
        assertEquals("Kjo ofertë është refuzuar tashmë.",
                assertThrows(KonfliktException.class, () -> service.prano(TOKEN)).getMessage());

        verifyNoInteractions(njoftimet);
    }

    @Test
    void skaduar_markohetE_dhe409() {
        Oferta para = oferta("s");
        para.setDataSkadimit(TANI.minusDays(1));
        Oferta pas = oferta("e");
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(para), Optional.of(pas));
        when(repo.pergjigjuNeLink(anyLong(), any(), any(), any())).thenReturn(0);
        when(repo.markoSkaduar(5L, TANI)).thenReturn(1);

        KonfliktException e = assertThrows(KonfliktException.class, () -> service.prano(TOKEN));

        assertEquals("Kjo ofertë ka skaduar.", e.getMessage());
        verify(repo).markoSkaduar(5L, TANI);
        verifyNoInteractions(njoftimet);
    }

    @Test
    void dyKlikime_eDytaMerr409() {
        when(repo.findByLinkToken(TOKEN)).thenReturn(
                Optional.of(oferta("s")), Optional.of(oferta("a")),   // 1st: before / after
                Optional.of(oferta("a")), Optional.of(oferta("a")));  // 2nd
        when(repo.pergjigjuNeLink(5L, "a", null, TANI)).thenReturn(1, 0);

        service.prano(TOKEN);
        assertThrows(KonfliktException.class, () -> service.prano(TOKEN));

        verify(njoftimet, times(1)).dergo(anyList(), any(), any(), anyMap());
    }

    @Test
    void njoftimiDeshton_kerkesaVazhdon() {
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(oferta("s")), Optional.of(oferta("a")));
        when(repo.pergjigjuNeLink(5L, "a", null, TANI)).thenReturn(1);
        doThrow(new RuntimeException("push down")).when(njoftimet).dergo(anyList(), any(), any(), anyMap());

        assertEquals("a", service.prano(TOKEN).statusi());
    }
}
