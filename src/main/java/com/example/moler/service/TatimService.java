package com.example.moler.service;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.Tatimet.PagaLlogaritur;
import com.example.moler.dto.Tatimet.TvshLlogaritur;
import com.example.moler.exception.TatimetMungojneException;
import com.example.moler.model.Tatim;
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
 */
@Service
public class TatimService {

    private final TatimRepository tatimRepository;

    public TatimService(TatimRepository tatimRepository) {
        this.tatimRepository = tatimRepository;
    }

    /** Pay calculator for the current company with the rates valid on the given date. */
    @Transactional(readOnly = true)
    public PagaKalkulator kalkulatorIPages(LocalDate data) {

        if (!TenantContext.isPayrollEnabled()) {
            return PagaKalkulator.paTatime();
        }

        return PagaKalkulator.meTatime(
                normaFikse(Tatim.PENSIONI_PUNTORI, data),
                normaFikse(Tatim.PENSIONI_PUNEDHENESI, data),
                normat(Tatim.TAP, data)
        );
    }

    /** Employee pension rate (percent) valid on the date; null when the company has payroll off. */
    @Transactional(readOnly = true)
    public BigDecimal pensioniPuntoriNeDate(LocalDate data) {

        if (!TenantContext.isPayrollEnabled()) {
            return null;
        }

        return normaFikse(Tatim.PENSIONI_PUNTORI, data);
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

        BigDecimal perqindja = normaFikse(Tatim.TVSH, data);
        BigDecimal tvsh = shuma.multiply(perqindja)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

        return new TvshLlogaritur(true, shuma, perqindja, tvsh, shuma.add(tvsh));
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
