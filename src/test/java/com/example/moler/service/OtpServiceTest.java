package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.configuration.TenantContext;
import com.example.moler.exception.DergimiDeshtoiException;
import com.example.moler.exception.TeShumeKerkesaException;
import com.example.moler.model.VerifikimiOtp;
import com.example.moler.model.menaxheri;
import com.example.moler.model.puntori;
import com.example.moler.otp.OtpDerguesi;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.PuntoriRepository;
import com.example.moler.repository.VerifikimiOtpRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

class OtpServiceTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Skopje");
    private static final LocalDateTime TANI = LocalDateTime.of(2026, 12, 18, 10, 0);

    private final VerifikimiOtpRepository otpRepository = mock(VerifikimiOtpRepository.class);
    private final MenaxheriRepository menaxheriRepository = mock(MenaxheriRepository.class);
    private final PuntoriRepository puntoriRepository = mock(PuntoriRepository.class);
    private final OtpDerguesi derguesi = mock(OtpDerguesi.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final JwtUtil jwtUtil = new JwtUtil("test-secret-key-test-secret-key-test-secret-key-0123456789");

    private final OtpService service = new OtpService(
            otpRepository, menaxheriRepository, puntoriRepository, derguesi, encoder, jwtUtil, "383",
            Clock.fixed(TANI.atZone(ZONA).toInstant(), ZONA));

    private final menaxheri menaxher = new menaxheri();
    private final menaxheri menaxherTjeter = new menaxheri();
    private final puntori puntor = new puntori();

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(5L);

        menaxher.setId(1L);
        menaxher.setNumriTelefonit("045 380 871");
        menaxher.setPassword("old");
        menaxher.setUsername("besa");
        menaxherTjeter.setId(2L);
        menaxherTjeter.setNumriTelefonit("044111222");

        puntor.setId(7L);
        puntor.setNumriTelefonit("049555666");
        puntor.setStatusi("a");
        puntor.setUsername("arben");

        when(menaxheriRepository.findAll()).thenReturn(List.of(menaxher, menaxherTjeter));
        when(menaxheriRepository.findById(1L)).thenReturn(Optional.of(menaxher));
        when(puntoriRepository.findAll()).thenReturn(List.of(puntor));
        when(puntoriRepository.findById(7L)).thenReturn(Optional.of(puntor));
        when(menaxheriRepository.findByUsername("besa")).thenReturn(Optional.of(menaxher));
        when(puntoriRepository.findByUsername("arben")).thenReturn(Optional.of(puntor));
        when(otpRepository.saveAndFlush(any(VerifikimiOtp.class))).thenAnswer(inv -> {
            VerifikimiOtp o = inv.getArgument(0);
            o.setId(100L);
            return o;
        });
        when(otpRepository.merrTentative(anyLong(), anyInt())).thenReturn(1);
        when(otpRepository.shenoSiTePerdorur(anyLong(), any())).thenReturn(1);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    // Sends a code and returns {saved row, plain code}
    private Object[] dergoFjalekalimin(String lloji, String username) {
        service.dergoKodinPerFjalekalimin(lloji, username);
        ArgumentCaptor<VerifikimiOtp> rreshti = ArgumentCaptor.forClass(VerifikimiOtp.class);
        ArgumentCaptor<String> kodi = ArgumentCaptor.forClass(String.class);
        verify(otpRepository).saveAndFlush(rreshti.capture());
        verify(derguesi).dergo(anyString(), kodi.capture());
        return new Object[]{rreshti.getValue(), kodi.getValue()};
    }

    private void kodiIHapur(VerifikimiOtp o) {
        when(otpRepository
                .findFirstByNumriTelefonitAndQellimiAndLlojiPerdoruesitAndIdPerdoruesitAndDataPerdorimitIsNullOrderByIdDesc(
                        eq(o.getNumriTelefonit()), eq(o.getQellimi()), eq(o.getLlojiPerdoruesit()), eq(o.getIdPerdoruesit())))
                .thenReturn(Optional.of(o));
        when(otpRepository.findById(o.getId())).thenReturn(Optional.of(o));
    }

    // ---------- forgotten password ----------

    @Test
    void fjalekalimi_dergonNeNumrinELlogarise() {
        // saved as "045 380 871": sent to the normalized form
        Object[] r = dergoFjalekalimin("menaxher", " besa ");
        VerifikimiOtp o = (VerifikimiOtp) r[0];
        String kodi = (String) r[1];

        assertEquals("+38345380871", o.getNumriTelefonit());
        assertEquals("HF", o.getQellimi());
        assertEquals("MN", o.getLlojiPerdoruesit());
        assertEquals(1L, o.getIdPerdoruesit());
        assertEquals(TANI, o.getDataKrijimit());
        assertEquals(TANI.plusMinutes(5), o.getDataSkadimit());
        assertTrue(kodi.matches("\\d{6}"));
        assertNotEquals(kodi, o.getKodiHash());
        assertTrue(encoder.matches(kodi, o.getKodiHash()));
        verify(derguesi).dergo("+38345380871", kodi);
        verify(otpRepository).anuloKodetEHapura("MN", 1L, "HF", TANI);
    }

    @Test
    void fjalekalimi_usernameIPanjohur_asgjeNukDergohet() {
        service.dergoKodinPerFjalekalimin("menaxher", "askush");
        verify(derguesi, never()).dergo(anyString(), anyString());
        verify(otpRepository, never()).saveAndFlush(any());
    }

    @Test
    void fjalekalimi_puntorJoaktiv_asgjeNukDergohet() {
        puntor.setStatusi("ja");
        service.dergoKodinPerFjalekalimin("puntor", "arben");
        verify(derguesi, never()).dergo(anyString(), anyString());
    }

    @Test
    void fjalekalimi_brendaMinutes_heshtazi() {
        VerifikimiOtp iFundit = new VerifikimiOtp();
        iFundit.setDataKrijimit(TANI.minusSeconds(30));
        when(otpRepository.findFirstByNumriTelefonitAndQellimiOrderByIdDesc("+38345380871", "HF"))
                .thenReturn(Optional.of(iFundit));

        service.dergoKodinPerFjalekalimin("menaxher", "besa");
        verify(derguesi, never()).dergo(anyString(), anyString());
    }

    @Test
    void fjalekalimi_shumeKodeNeOre_heshtazi() {
        when(otpRepository.countByNumriTelefonitAndQellimiAndDataKrijimitAfter(eq("+38345380871"), eq("HF"), any()))
                .thenReturn(5L);

        service.dergoKodinPerFjalekalimin("menaxher", "besa");
        verify(derguesi, never()).dergo(anyString(), anyString());
    }

    @Test
    void fjalekalimi_llojiGabim_400() {
        assertThrows(IllegalArgumentException.class,
                () -> service.dergoKodinPerFjalekalimin("admin", "besa"));
    }

    @Test
    void fjalekalimi_menaxherIKerkuarSiPuntor_asgjeNukDergohet() {
        // "besa" is a manager: the worker button must not find her
        service.dergoKodinPerFjalekalimin("puntor", "besa");
        verify(derguesi, never()).dergo(anyString(), anyString());
    }

    @Test
    void fjalekalimi_paTelefonValid_asgjeNukDergohet() {
        menaxher.setNumriTelefonit("abc");
        service.dergoKodinPerFjalekalimin("menaxher", "besa");
        verify(derguesi, never()).dergo(anyString(), anyString());
    }

    @Test
    void fjalekalimi_paUsername_400() {
        assertThrows(IllegalArgumentException.class, () -> service.dergoKodinPerFjalekalimin("menaxher", " "));
    }

    @Test
    void fjalekalimi_dergimiDeshtoi_503() {
        doThrow(new DergimiDeshtoiException("x")).when(derguesi).dergo(anyString(), anyString());
        assertThrows(DergimiDeshtoiException.class,
                () -> service.dergoKodinPerFjalekalimin("menaxher", "besa"));
    }

    @Test
    void verifiko_kodiSakte_tokenDheNdryshimi() {
        Object[] r = dergoFjalekalimin("menaxher", "besa");
        VerifikimiOtp o = (VerifikimiOtp) r[0];
        kodiIHapur(o);

        String token = service.verifikoKodinPerFjalekalimin("menaxher", "besa", (String) r[1]);

        assertTrue(jwtUtil.validatePasswordResetToken(token));
        assertFalse(jwtUtil.validateToken(token), "must not work as an access token");
        assertEquals(100L, jwtUtil.extractOtpId(token));
        verify(otpRepository).merrTentative(100L, 5);
        verify(otpRepository, never()).shenoSiTePerdorur(anyLong(), any());

        service.ndryshoFjalekalimin(token, "fjalekalimi-ri");

        verify(otpRepository).shenoSiTePerdorur(100L, TANI);
        assertTrue(encoder.matches("fjalekalimi-ri", menaxher.getPassword()));
        verify(menaxheriRepository).save(menaxher);
    }

    @Test
    void verifiko_kodiGabim_400() {
        Object[] r = dergoFjalekalimin("menaxher", "besa");
        kodiIHapur((VerifikimiOtp) r[0]);
        String gabim = "123456".equals(r[1]) ? "654321" : "123456";

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.verifikoKodinPerFjalekalimin("menaxher", "besa", gabim));
        assertEquals(OtpService.KODI_I_PASAKTE, e.getMessage());
    }

    @Test
    void verifiko_skaduar_400() {
        Object[] r = dergoFjalekalimin("menaxher", "besa");
        VerifikimiOtp o = (VerifikimiOtp) r[0];
        o.setDataSkadimit(TANI);
        kodiIHapur(o);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.verifikoKodinPerFjalekalimin("menaxher", "besa", (String) r[1]));
        assertEquals(OtpService.KODI_KA_SKADUAR, e.getMessage());
    }

    @Test
    void verifiko_paTentativa_400EdheMeKodSakte() {
        Object[] r = dergoFjalekalimin("menaxher", "besa");
        kodiIHapur((VerifikimiOtp) r[0]);
        when(otpRepository.merrTentative(anyLong(), anyInt())).thenReturn(0);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.verifikoKodinPerFjalekalimin("menaxher", "besa", (String) r[1]));
        assertEquals(OtpService.SHUME_TENTATIVA, e.getMessage());
    }

    @Test
    void verifiko_paKod_400() {
        assertThrows(IllegalArgumentException.class,
                () -> service.verifikoKodinPerFjalekalimin("menaxher", "besa", "123456"));
        assertThrows(IllegalArgumentException.class,
                () -> service.verifikoKodinPerFjalekalimin("menaxher", "besa", "12ab"));
    }

    @Test
    void ndrysho_tokeniPerdorurTashme_400() {
        Object[] r = dergoFjalekalimin("menaxher", "besa");
        kodiIHapur((VerifikimiOtp) r[0]);
        String token = service.verifikoKodinPerFjalekalimin("menaxher", "besa", (String) r[1]);
        when(otpRepository.shenoSiTePerdorur(anyLong(), any())).thenReturn(0);

        assertThrows(IllegalArgumentException.class, () -> service.ndryshoFjalekalimin(token, "fjalekalimi-ri"));
        assertEquals("old", menaxher.getPassword());
    }

    @Test
    void ndrysho_tenantTjeter_400() {
        Object[] r = dergoFjalekalimin("menaxher", "besa");
        kodiIHapur((VerifikimiOtp) r[0]);
        String token = service.verifikoKodinPerFjalekalimin("menaxher", "besa", (String) r[1]);
        TenantContext.setTenantId(6L);

        assertThrows(IllegalArgumentException.class, () -> service.ndryshoFjalekalimin(token, "fjalekalimi-ri"));
    }

    @Test
    void ndrysho_fjalekalimShkurter_400() {
        Object[] r = dergoFjalekalimin("menaxher", "besa");
        kodiIHapur((VerifikimiOtp) r[0]);
        String token = service.verifikoKodinPerFjalekalimin("menaxher", "besa", (String) r[1]);

        assertThrows(IllegalArgumentException.class, () -> service.ndryshoFjalekalimin(token, "short"));
        verify(otpRepository, never()).shenoSiTePerdorur(anyLong(), any());
    }

    @Test
    void ndrysho_tokenAccess_400() {
        String access = jwtUtil.generateToken(1L, "m", "ROLE_MENAXHER", 5L);
        assertThrows(IllegalArgumentException.class, () -> service.ndryshoFjalekalimin(access, "fjalekalimi-ri"));
    }

    // ---------- change phone number ----------

    @Test
    void telefoni_dergonNeNumrinERi() {
        service.dergoKodinPerTelefonin("ROLE_PUNTOR", 7L, "044 999 888");

        ArgumentCaptor<VerifikimiOtp> rreshti = ArgumentCaptor.forClass(VerifikimiOtp.class);
        verify(otpRepository).saveAndFlush(rreshti.capture());
        assertEquals("+38344999888", rreshti.getValue().getNumriTelefonit());
        assertEquals("NT", rreshti.getValue().getQellimi());
        assertEquals("PU", rreshti.getValue().getLlojiPerdoruesit());
        verify(derguesi).dergo(eq("+38344999888"), anyString());
    }

    @Test
    void telefoni_numriAktual_400() {
        assertThrows(IllegalArgumentException.class,
                () -> service.dergoKodinPerTelefonin("ROLE_MENAXHER", 1L, "+38345380871"));
        verify(derguesi, never()).dergo(anyString(), anyString());
    }

    @Test
    void telefoni_numriIZene_400() {
        assertThrows(IllegalArgumentException.class,
                () -> service.dergoKodinPerTelefonin("ROLE_MENAXHER", 1L, "+383 44 111 222"));
        verify(derguesi, never()).dergo(anyString(), anyString());
    }

    @Test
    void telefoni_shumeKode_429() {
        when(otpRepository.countByLlojiPerdoruesitAndIdPerdoruesitAndQellimiAndDataKrijimitAfter(
                eq("MN"), eq(1L), eq("NT"), any())).thenReturn(5L);

        assertThrows(TeShumeKerkesaException.class,
                () -> service.dergoKodinPerTelefonin("ROLE_MENAXHER", 1L, "044999888"));
    }

    @Test
    void telefoni_kodiSakte_ruhetNumri() {
        service.dergoKodinPerTelefonin("ROLE_MENAXHER", 1L, "044999888");
        ArgumentCaptor<VerifikimiOtp> rreshti = ArgumentCaptor.forClass(VerifikimiOtp.class);
        ArgumentCaptor<String> kodi = ArgumentCaptor.forClass(String.class);
        verify(otpRepository).saveAndFlush(rreshti.capture());
        verify(derguesi).dergo(anyString(), kodi.capture());
        kodiIHapur(rreshti.getValue());

        String numri = service.ndryshoTelefonin("ROLE_MENAXHER", 1L, "044 999 888", kodi.getValue());

        assertEquals("044999888", numri);
        assertEquals("044999888", menaxher.getNumriTelefonit());
        verify(otpRepository).shenoSiTePerdorur(100L, TANI);
        verify(menaxheriRepository).saveAndFlush(menaxher);
    }

    @Test
    void telefoni_kodiGabim_numriNukNdryshon() {
        service.dergoKodinPerTelefonin("ROLE_MENAXHER", 1L, "044999888");
        ArgumentCaptor<VerifikimiOtp> rreshti = ArgumentCaptor.forClass(VerifikimiOtp.class);
        ArgumentCaptor<String> kodi = ArgumentCaptor.forClass(String.class);
        verify(otpRepository).saveAndFlush(rreshti.capture());
        verify(derguesi).dergo(anyString(), kodi.capture());
        kodiIHapur(rreshti.getValue());
        String gabim = "123456".equals(kodi.getValue()) ? "654321" : "123456";

        assertThrows(IllegalArgumentException.class,
                () -> service.ndryshoTelefonin("ROLE_MENAXHER", 1L, "044999888", gabim));
        assertEquals("045 380 871", menaxher.getNumriTelefonit());
        verify(otpRepository, never()).shenoSiTePerdorur(anyLong(), any());
    }
}
