package com.example.moler.service;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.CompanyDTO.KllapaTap;
import com.example.moler.dto.CompanyDTO.NormaTatimit;
import com.example.moler.dto.CompanyDTO.TatimetEKompanise;
import com.example.moler.dto.Tatimet.PagaLlogaritur;
import com.example.moler.dto.Tatimet.TvshLlogaritur;
import com.example.moler.exception.TatimetMungojneException;
import com.example.moler.model.Tatim;
import com.example.moler.repository.NormatEKompaniseRepository;
import com.example.moler.repository.NormatEKompaniseRepository.NormaLigjore;
import com.example.moler.repository.NormatEKompaniseRepository.NormatEKompanise;
import com.example.moler.repository.TatimRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Tax calculations. Rates come from dbo.tatimet; whether they apply comes from
 * the company's flags (companyauth.tvsh_enabled / payroll_enabled, in TenantContext).
 * A flag that is off means no rate is read and nothing is deducted or added.
 * A company may set its own VAT / pension rates (companyauth.*_perqindja);
 * those replace the legal rate. TAP brackets always come from dbo.tatimet.
 */
@Service
public class TatimService {

    private final TatimRepository tatimRepository;
    private final NormatEKompaniseRepository normatEKompaniseRepository;

    public TatimService(TatimRepository tatimRepository,
                        NormatEKompaniseRepository normatEKompaniseRepository) {
        this.tatimRepository = tatimRepository;
        this.normatEKompaniseRepository = normatEKompaniseRepository;
    }

    /** Pay calculator for the current company with the rates valid on the given date. */
    @Transactional(readOnly = true)
    public PagaKalkulator kalkulatorIPages(LocalDate data) {

        if (!TenantContext.isPayrollEnabled()) {
            return PagaKalkulator.paTatime();
        }

        NormatEKompanise teKompanise = normatEKompanise();

        return PagaKalkulator.meTatime(
                ose(teKompanise.pensioniPuntori(), Tatim.PENSIONI_PUNTORI, data),
                ose(teKompanise.pensioniPunedhenesi(), Tatim.PENSIONI_PUNEDHENESI, data),
                normat(Tatim.TAP, data)
        );
    }

    /** Pay after taxes for one gross amount. For many workers use kalkulatorIPages once. */
    @Transactional(readOnly = true)
    public PagaLlogaritur llogaritPagen(BigDecimal bruto, LocalDate data) {
        return kalkulatorIPages(data).llogarit(bruto);
    }

    /** VAT on an amount without VAT, for the current company. */
    @Transactional(readOnly = true)
    public TvshLlogaritur llogaritTvsh(BigDecimal paTvsh, LocalDate data) {

        BigDecimal shuma = (paTvsh == null ? BigDecimal.ZERO : paTvsh).setScale(2, RoundingMode.HALF_UP);

        if (!TenantContext.isTvshEnabled()) {
            BigDecimal zero = BigDecimal.ZERO.setScale(2);
            return new TvshLlogaritur(false, shuma, zero, zero, shuma);
        }

        BigDecimal perqindja = ose(normatEKompanise().tvsh(), Tatim.TVSH, data);
        BigDecimal tvsh = shuma.multiply(perqindja)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

        return new TvshLlogaritur(true, shuma, perqindja, tvsh, shuma.add(tvsh));
    }

    /**
     * Rates of a company account as shown on GET /company/me: its own rate where set,
     * else the legal one. Missing legal rates are returned as null, not thrown.
     */
    // JDBC only (app login), no tenant connection: see NormatEKompaniseRepository.normatLigjore
    public TatimetEKompanise normatEKompanise(Long companyId, LocalDate data) {

        NormatEKompanise teKompanise = normatEKompaniseRepository.perKompani(companyId);
        List<NormaLigjore> ligjore = normatEKompaniseRepository.normatLigjore(data);

        List<KllapaTap> tap = ligjore.stream()
                .filter(n -> Tatim.TAP.equals(n.lloji()))
                .map(n -> new KllapaTap(n.kufiriPoshtem(), n.kufiriSiperm(), n.perqindja()))
                .toList();

        return new TatimetEKompanise(
                norma(teKompanise.tvsh(), Tatim.TVSH, ligjore),
                norma(teKompanise.pensioniPuntori(), Tatim.PENSIONI_PUNTORI, ligjore),
                norma(teKompanise.pensioniPunedhenesi(), Tatim.PENSIONI_PUNEDHENESI, ligjore),
                tap
        );
    }

    private static NormaTatimit norma(BigDecimal eKompanise, String lloji, List<NormaLigjore> ligjore) {
        BigDecimal standarde = ligjore.stream()
                .filter(n -> lloji.equals(n.lloji()))
                .map(NormaLigjore::perqindja)
                .findFirst()
                .orElse(null);
        return new NormaTatimit(
                eKompanise != null ? eKompanise : standarde,
                standarde,
                eKompanise != null
        );
    }

    private NormatEKompanise normatEKompanise() {
        return normatEKompaniseRepository.perTenant(TenantContext.getTenantId());
    }

    // The company's own rate if set, else the legal rate
    private BigDecimal ose(BigDecimal eKompanise, String lloji, LocalDate data) {
        return eKompanise != null ? eKompanise : normaFikse(lloji, data);
    }

    private BigDecimal normaFikse(String lloji, LocalDate data) {
        return normat(lloji, data).get(0).getPerqindja();
    }

    private List<Tatim> normat(String lloji, LocalDate data) {

        List<Tatim> normat = tatimRepository.findValideNeDate(lloji, data);

        if (normat.isEmpty()) {
            throw new TatimetMungojneException(
                    "Norma e tatimit '" + lloji + "' nuk është caktuar për datën " + data
                            + ". Kontaktoni administratorin.");
        }

        return normat;
    }
}
