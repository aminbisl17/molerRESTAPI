package com.example.moler.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;

/**
 * One tax rate, shared by all tenants (dbo.tatimet).
 * lloji: "tvsh", "pensioni_puntori", "pensioni_punedhenesi", "tap".
 * Flat rates have no bracket limits; TAP has one row per bracket.
 * A rate is valid from data_fillimit to data_mbarimit (null = still valid).
 */
@Entity
@Table(name = "tatimet", schema = "dbo")
public class Tatim {

    public static final String TVSH = "tvsh";
    public static final String PENSIONI_PUNTORI = "pensioni_puntori";
    public static final String PENSIONI_PUNEDHENESI = "pensioni_punedhenesi";
    public static final String TAP = "tap";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lloji", nullable = false, length = 30)
    private String lloji;

    // Percentage, e.g. 18.00 = 18%
    @Column(name = "perqindja", nullable = false, precision = 5, scale = 2)
    private BigDecimal perqindja;

    // TAP bracket lower limit; null for flat rates
    @Column(name = "kufiri_poshtem", precision = 12, scale = 2)
    private BigDecimal kufiriPoshtem;

    // TAP bracket upper limit; null = no upper limit
    @Column(name = "kufiri_siperm", precision = 12, scale = 2)
    private BigDecimal kufiriSiperm;

    @Column(name = "data_fillimit", nullable = false)
    private LocalDate dataFillimit;

    // Null = still valid
    @Column(name = "data_mbarimit")
    private LocalDate dataMbarimit;

    @Column(name = "data_krijimit", insertable = false, updatable = false)
    private LocalDateTime dataKrijimit;

    public Long getId() {
        return id;
    }

    public String getLloji() {
        return lloji;
    }

    public void setLloji(String lloji) {
        this.lloji = lloji;
    }

    public BigDecimal getPerqindja() {
        return perqindja;
    }

    public void setPerqindja(BigDecimal perqindja) {
        this.perqindja = perqindja;
    }

    public BigDecimal getKufiriPoshtem() {
        return kufiriPoshtem;
    }

    public void setKufiriPoshtem(BigDecimal kufiriPoshtem) {
        this.kufiriPoshtem = kufiriPoshtem;
    }

    public BigDecimal getKufiriSiperm() {
        return kufiriSiperm;
    }

    public void setKufiriSiperm(BigDecimal kufiriSiperm) {
        this.kufiriSiperm = kufiriSiperm;
    }

    public LocalDate getDataFillimit() {
        return dataFillimit;
    }

    public void setDataFillimit(LocalDate dataFillimit) {
        this.dataFillimit = dataFillimit;
    }

    public LocalDate getDataMbarimit() {
        return dataMbarimit;
    }

    public void setDataMbarimit(LocalDate dataMbarimit) {
        this.dataMbarimit = dataMbarimit;
    }

    public LocalDateTime getDataKrijimit() {
        return dataKrijimit;
    }
}
