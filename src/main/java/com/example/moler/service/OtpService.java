package com.example.moler.service;

import com.example.moler.authentication.JwtUtil;
import com.example.moler.configuration.TenantContext;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.exception.TeShumeKerkesaException;
import com.example.moler.model.VerifikimiOtp;
import com.example.moler.model.menaxheri;
import com.example.moler.model.puntori;
import com.example.moler.otp.OtpDerguesi;
import com.example.moler.otp.TelefoniFormat;
import com.example.moler.repository.MenaxheriRepository;
import com.example.moler.repository.PuntoriRepository;
import com.example.moler.repository.VerifikimiOtpRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

/**
 * One-time codes (table verifikimi_otp) for:
 * - a forgotten password (public, user found by username + type, code sent to the phone saved on the
 *   account): kodi -> verifiko (reset token) -> ndrysho;
 * - changing the phone number (logged-in user): the code goes to the NEW number, then it is saved.
 * Codes: 6 digits, BCrypt hash, valid 5 min, 5 attempts, a new code replaces the older one.
 * Sending: at most 1 per minute and 5 per hour per number (and 5 per hour per user for a phone change).
 * Times are Europe/Skopje, set here (not by the DB).
 */
@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);

    public static final String QELLIMI_TELEFONI = "NT";
    public static final String QELLIMI_FJALEKALIMI = "HF";
    public static final String LLOJI_MENAXHER = "MN";
    public static final String LLOJI_PUNTOR = "PU";

    public static final int VLEFSHMERIA_MINUTA = 5;
    static final int MAX_TENTATIVA = 5;
    static final int PRITJA_SEKONDA = 60;
    static final int MAX_KODE_NE_ORE = 5;

    static final String KODI_I_PASAKTE = "Kodi është i pasaktë.";
    static final String KODI_NUK_U_GJET = "Kodi është i pasaktë ose ka skaduar. Kërkoni një kod të ri.";
    static final String KODI_KA_SKADUAR = "Kodi ka skaduar. Kërkoni një kod të ri.";
    static final String SHUME_TENTATIVA = "Keni provuar shumë herë. Kërkoni një kod të ri.";
    static final String SESIONI_KA_SKADUAR = "Koha për ndryshimin e fjalëkalimit ka skaduar. Kërkoni një kod të ri.";
    static final String SHUME_KODE = "Keni kërkuar shumë kode. Provoni përsëri pas pak minutash.";

    private static final ZoneId ZONA = ZoneId.of("Europe/Skopje");

    private final VerifikimiOtpRepository otpRepository;
    private final MenaxheriRepository menaxheriRepository;
    private final PuntoriRepository puntoriRepository;
    private final OtpDerguesi derguesi;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final String prefiksiIShtetit;
    private final Clock ora;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public OtpService(
            VerifikimiOtpRepository otpRepository,
            MenaxheriRepository menaxheriRepository,
            PuntoriRepository puntoriRepository,
            OtpDerguesi derguesi,
            BCryptPasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            @Value("${app.otp.prefiksi-i-shtetit:383}") String prefiksiIShtetit
    ) {
        this(otpRepository, menaxheriRepository, puntoriRepository, derguesi, passwordEncoder, jwtUtil,
                prefiksiIShtetit, Clock.system(ZONA));
    }

    OtpService(
            VerifikimiOtpRepository otpRepository,
            MenaxheriRepository menaxheriRepository,
            PuntoriRepository puntoriRepository,
            OtpDerguesi derguesi,
            BCryptPasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            String prefiksiIShtetit,
            Clock ora
    ) {
        this.otpRepository = otpRepository;
        this.menaxheriRepository = menaxheriRepository;
        this.puntoriRepository = puntoriRepository;
        this.derguesi = derguesi;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.prefiksiIShtetit = prefiksiIShtetit;
        this.ora = ora;
    }

    private record Perdoruesi(String lloji, Long id, String numriTelefonit) {
    }

    // ==================================================
    // FORGOTTEN PASSWORD (public)
    // ==================================================

    /**
     * Sends a code to the phone saved on the account with this username (manager or worker, as the login
     * button picked). Unknown username, inactive worker, no valid phone saved or too many codes: nothing is
     * sent and the caller still answers the same, so usernames can't be probed.
     */
    @Transactional
    public void dergoKodinPerFjalekalimin(String lloji, String username) {
        String l = llojiNgaApi(lloji);
        kontrolloUsername(username);

        Optional<Perdoruesi> perdoruesi = gjejSipasUsername(l, username);
        String numri = perdoruesi
                .map(p -> TelefoniFormat.normalizo(p.numriTelefonit(), prefiksiIShtetit))
                .orElse(null);
        if (numri == null) {
            if (perdoruesi.isPresent()) {
                log.warn("OTP (forgot password): user {} {} has no valid phone number, no code sent",
                        l, perdoruesi.get().id());
            }
            return;
        }

        LocalDateTime tani = tani();
        if (!lejohetDergimiNeNumer(numri, QELLIMI_FJALEKALIMI, tani)) {
            log.info("OTP (forgot password): too many codes for one number, not sent");
            return;
        }

        krijoDheDergo(perdoruesi.get(), numri, QELLIMI_FJALEKALIMI, tani);
    }

    /**
     * Checks the code and returns a reset token (10 min) for {@link #ndryshoFjalekalimin}.
     * The code stays open until the password is changed. A wrong code still uses an attempt (committed).
     */
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public String verifikoKodinPerFjalekalimin(String lloji, String username, String kodi) {
        String l = llojiNgaApi(lloji);
        kontrolloUsername(username);
        kontrolloFormatinEKodit(kodi);

        Perdoruesi p = gjejSipasUsername(l, username)
                .orElseThrow(() -> new IllegalArgumentException(KODI_NUK_U_GJET));
        String numri = TelefoniFormat.normalizo(p.numriTelefonit(), prefiksiIShtetit);
        if (numri == null) {
            throw new IllegalArgumentException(KODI_NUK_U_GJET);
        }

        VerifikimiOtp otp = kontrolloKodin(p, numri, QELLIMI_FJALEKALIMI, kodi, tani());

        return jwtUtil.generatePasswordResetToken(
                p.id(), roliNgaLloji(l), TenantContext.getTenantId(), otp.getId());
    }

    /** Sets the new password with a reset token; the code is used up, so the token works once. */
    @Transactional
    public void ndryshoFjalekalimin(String resetToken, String fjalekalimiRi) {
        if (resetToken == null || resetToken.isBlank()
                || !jwtUtil.validatePasswordResetToken(resetToken)) {
            throw new IllegalArgumentException(SESIONI_KA_SKADUAR);
        }

        Long tenantId = jwtUtil.extractTenantId(resetToken);
        if (tenantId == null || !tenantId.equals(TenantContext.getTenantId())) {
            throw new IllegalArgumentException(SESIONI_KA_SKADUAR);
        }

        kontrolloFjalekalimin(fjalekalimiRi);

        String lloji = llojiNgaRoli(jwtUtil.extractRole(resetToken));
        Long id = jwtUtil.extractId(resetToken);
        Long otpId = jwtUtil.extractOtpId(resetToken);

        VerifikimiOtp otp = otpId == null ? null : otpRepository.findById(otpId).orElse(null);
        if (otp == null
                || !QELLIMI_FJALEKALIMI.equals(otp.getQellimi())
                || !lloji.equals(otp.getLlojiPerdoruesit())
                || !otp.getIdPerdoruesit().equals(id)
                || otpRepository.shenoSiTePerdorur(otpId, tani()) != 1) {
            throw new IllegalArgumentException(SESIONI_KA_SKADUAR);
        }

        String hash = passwordEncoder.encode(fjalekalimiRi);

        if (LLOJI_MENAXHER.equals(lloji)) {
            menaxheri m = menaxheriRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException(SESIONI_KA_SKADUAR));
            m.setPassword(hash);
            menaxheriRepository.save(m);
        } else {
            puntori p = puntoriRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException(SESIONI_KA_SKADUAR));
            p.setPassword(hash);
            puntoriRepository.save(p);
        }
    }

    // ==================================================
    // CHANGE PHONE NUMBER (logged-in manager or worker)
    // ==================================================

    /** Sends a code to the new number. Too many codes -> 429. */
    @Transactional
    public void dergoKodinPerTelefonin(String roli, Long idPerdoruesit, String numriRi) {
        String l = llojiNgaRoli(roli);
        String numri = normalizo(numriRi);
        Perdoruesi p = gjejSipasId(l, idPerdoruesit);

        kontrolloNumrinERi(p, numri);

        LocalDateTime tani = tani();
        if (!lejohetDergimiNeNumer(numri, QELLIMI_TELEFONI, tani)
                || otpRepository.countByLlojiPerdoruesitAndIdPerdoruesitAndQellimiAndDataKrijimitAfter(
                        l, p.id(), QELLIMI_TELEFONI, tani.minusHours(1)) >= MAX_KODE_NE_ORE) {
            throw new TeShumeKerkesaException(SHUME_KODE);
        }

        krijoDheDergo(p, numri, QELLIMI_TELEFONI, tani);
    }

    /** Checks the code sent to the new number and saves it (0XXXXXXXX for +383 numbers). Returns the saved form. */
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public String ndryshoTelefonin(String roli, Long idPerdoruesit, String numriRi, String kodi) {
        String l = llojiNgaRoli(roli);
        String numri = normalizo(numriRi);
        kontrolloFormatinEKodit(kodi);
        Perdoruesi p = gjejSipasId(l, idPerdoruesit);

        // Before the code is checked, so a taken number doesn't use the code up
        kontrolloNumrinERi(p, numri);

        LocalDateTime tani = tani();
        VerifikimiOtp otp = kontrolloKodin(p, numri, QELLIMI_TELEFONI, kodi, tani);

        if (otpRepository.shenoSiTePerdorur(otp.getId(), tani) != 1) {
            throw new IllegalArgumentException(KODI_NUK_U_GJET);
        }

        // Saved in the same form as every other number (0XXXXXXXX for the home country)
        String ruajtur = neFormenERuajtur(numri);

        if (LLOJI_MENAXHER.equals(l)) {
            menaxheri m = menaxheriRepository.findById(p.id())
                    .orElseThrow(() -> new ResourceNotFoundException("Menaxheri nuk u gjet."));
            m.setNumriTelefonit(ruajtur);
            menaxheriRepository.saveAndFlush(m);
        } else {
            puntori pu = puntoriRepository.findById(p.id())
                    .orElseThrow(() -> new ResourceNotFoundException("Punëtori nuk u gjet."));
            pu.setNumriTelefonit(ruajtur);
            puntoriRepository.saveAndFlush(pu);
        }

        return ruajtur;
    }

    // +38344123456 -> 044123456 (the app and the other endpoints store numbers this way);
    // a foreign number stays in E.164 form
    private String neFormenERuajtur(String e164) {
        String vendor = "+" + prefiksiIShtetit;
        return e164.startsWith(vendor) ? "0" + e164.substring(vendor.length()) : e164;
    }

    // ==================================================
    // HELPERS
    // ==================================================

    private void krijoDheDergo(Perdoruesi p, String numri, String qellimi, LocalDateTime tani) {
        otpRepository.fshiTeVjetrat(tani.minusDays(1));
        otpRepository.anuloKodetEHapura(p.lloji(), p.id(), qellimi, tani);

        String kodi = String.format("%06d", random.nextInt(1_000_000));

        VerifikimiOtp otp = new VerifikimiOtp();
        otp.setNumriTelefonit(numri);
        otp.setQellimi(qellimi);
        otp.setLlojiPerdoruesit(p.lloji());
        otp.setIdPerdoruesit(p.id());
        otp.setKodiHash(passwordEncoder.encode(kodi));
        otp.setTentativat(0);
        otp.setDataKrijimit(tani);
        otp.setDataSkadimit(tani.plusMinutes(VLEFSHMERIA_MINUTA));
        otpRepository.saveAndFlush(otp);

        // Fails with DergimiDeshtoiException (503): the transaction rolls back, so the row is not kept
        derguesi.dergo(numri, kodi);
    }

    private VerifikimiOtp kontrolloKodin(
            Perdoruesi p, String numri, String qellimi, String kodi, LocalDateTime tani) {

        VerifikimiOtp otp = otpRepository
                .findFirstByNumriTelefonitAndQellimiAndLlojiPerdoruesitAndIdPerdoruesitAndDataPerdorimitIsNullOrderByIdDesc(
                        numri, qellimi, p.lloji(), p.id())
                .orElseThrow(() -> new IllegalArgumentException(KODI_NUK_U_GJET));

        if (!otp.getDataSkadimit().isAfter(tani)) {
            throw new IllegalArgumentException(KODI_KA_SKADUAR);
        }

        // Atomic, so parallel guesses can't get more than MAX_TENTATIVA tries
        if (otpRepository.merrTentative(otp.getId(), MAX_TENTATIVA) != 1) {
            throw new IllegalArgumentException(SHUME_TENTATIVA);
        }

        if (!passwordEncoder.matches(kodi, otp.getKodiHash())) {
            throw new IllegalArgumentException(KODI_I_PASAKTE);
        }

        return otp;
    }

    private boolean lejohetDergimiNeNumer(String numri, String qellimi, LocalDateTime tani) {
        Optional<VerifikimiOtp> ifundit =
                otpRepository.findFirstByNumriTelefonitAndQellimiOrderByIdDesc(numri, qellimi);

        if (ifundit.isPresent()
                && ifundit.get().getDataKrijimit().isAfter(tani.minusSeconds(PRITJA_SEKONDA))) {
            return false;
        }

        return otpRepository.countByNumriTelefonitAndQellimiAndDataKrijimitAfter(
                numri, qellimi, tani.minusHours(1)) < MAX_KODE_NE_ORE;
    }

    // Forgotten password: the account with this username; workers only while active
    private Optional<Perdoruesi> gjejSipasUsername(String lloji, String username) {
        String u = username.trim();

        if (LLOJI_MENAXHER.equals(lloji)) {
            return menaxheriRepository.findByUsername(u)
                    .map(m -> new Perdoruesi(LLOJI_MENAXHER, m.getId(), m.getNumriTelefonit()));
        }

        return puntoriRepository.findByUsername(u)
                .filter(p -> p.getStatusi() != null && "a".equalsIgnoreCase(p.getStatusi().trim()))
                .map(p -> new Perdoruesi(LLOJI_PUNTOR, p.getId(), p.getNumriTelefonit()));
    }

    private Perdoruesi gjejSipasId(String lloji, Long id) {
        if (id == null) {
            throw new ResourceNotFoundException("Përdoruesi nuk u gjet.");
        }

        if (LLOJI_MENAXHER.equals(lloji)) {
            menaxheri m = menaxheriRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Menaxheri nuk u gjet."));
            return new Perdoruesi(LLOJI_MENAXHER, m.getId(), m.getNumriTelefonit());
        }

        puntori p = puntoriRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Punëtori nuk u gjet."));
        return new Perdoruesi(LLOJI_PUNTOR, p.getId(), p.getNumriTelefonit());
    }

    // New number: not the current one and not used by another user of the same type
    private void kontrolloNumrinERi(Perdoruesi p, String numri) {
        if (TelefoniFormat.teNjejte(p.numriTelefonit(), numri, prefiksiIShtetit)) {
            throw new IllegalArgumentException("Ky është numri juaj aktual.");
        }

        boolean zene = LLOJI_MENAXHER.equals(p.lloji())
                ? menaxheriRepository.findAll().stream()
                        .anyMatch(m -> !m.getId().equals(p.id())
                                && TelefoniFormat.teNjejte(m.getNumriTelefonit(), numri, prefiksiIShtetit))
                : puntoriRepository.findAll().stream()
                        .anyMatch(pu -> !pu.getId().equals(p.id())
                                && TelefoniFormat.teNjejte(pu.getNumriTelefonit(), numri, prefiksiIShtetit));

        if (zene) {
            throw new IllegalArgumentException("Ky numër telefoni është në përdorim.");
        }
    }

    private String normalizo(String numriTelefonit) {
        if (numriTelefonit == null || numriTelefonit.isBlank()) {
            throw new IllegalArgumentException("Numri i telefonit është i obligueshëm.");
        }

        String numri = TelefoniFormat.normalizo(numriTelefonit, prefiksiIShtetit);
        if (numri == null) {
            throw new IllegalArgumentException("Numri i telefonit nuk është valid.");
        }
        return numri;
    }

    private static void kontrolloUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Emri i përdoruesit është i obligueshëm.");
        }
    }

    private static void kontrolloFormatinEKodit(String kodi) {
        if (kodi == null || !kodi.trim().matches("\\d{6}")) {
            throw new IllegalArgumentException("Kodi duhet të ketë 6 shifra.");
        }
    }

    private static void kontrolloFjalekalimin(String fjalekalimi) {
        if (fjalekalimi == null || fjalekalimi.length() < 8) {
            throw new IllegalArgumentException("Fjalëkalimi duhet të ketë të paktën 8 karaktere.");
        }
    }

    static String llojiNgaApi(String lloji) {
        if (lloji != null) {
            switch (lloji.trim().toLowerCase()) {
                case "menaxher", "menaxheri" -> {
                    return LLOJI_MENAXHER;
                }
                case "puntor", "puntori" -> {
                    return LLOJI_PUNTOR;
                }
                default -> {
                }
            }
        }
        throw new IllegalArgumentException("Lloji duhet të jetë 'menaxher' ose 'puntor'.");
    }

    private static String llojiNgaRoli(String roli) {
        if ("ROLE_MENAXHER".equals(roli)) {
            return LLOJI_MENAXHER;
        }
        if ("ROLE_PUNTOR".equals(roli)) {
            return LLOJI_PUNTOR;
        }
        throw new org.springframework.security.access.AccessDeniedException("Nevoitet qasja e menaxherit ose punëtorit.");
    }

    private static String roliNgaLloji(String lloji) {
        return LLOJI_MENAXHER.equals(lloji) ? "ROLE_MENAXHER" : "ROLE_PUNTOR";
    }

    private LocalDateTime tani() {
        return LocalDateTime.now(ora);
    }
}
