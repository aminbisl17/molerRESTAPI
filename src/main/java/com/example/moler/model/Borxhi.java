package com.example.moler.model;

import jakarta.persistence.*;
import org.hibernate.Hibernate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Money a worker owes the company (table borxhet, in every tenant schema).
 * metoda_e_pageses: "k" = kompensim i rroges, "t" = tjeter (CHECK in the DB).
 * statusi: "w" = ne pritje, "p" = paguar, "d" = shtyre, "c" = anuluar (CHECK in the DB).
 * CHECKs also require 0 <= paguar <= shuma, data_e_perfundimit exactly when statusi = "p" and
 * data_e_anulimit exactly when statusi = "c" (BorxhiService fills and clears them).
 * data_e_aprovimit is set by the DB default. The FKs to puntori and menaxheri have no
 * cascade: a worker or manager with debts can't be deleted.
 */
@Entity
@Table(name = "borxhet")
public class Borxhi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_puntorit", updatable = false)
    private puntori puntori;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_menaxherit", updatable = false)
    private menaxheri menaxheri;

    // Optional: the approved worker request this debt was created from. A filtered unique index
    // allows only one debt that isn't cancelled per request.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_kerkeses")
    private Kerkesa kerkesa;

    @Column(name = "shuma", nullable = false, precision = 18, scale = 2)
    private BigDecimal shuma = BigDecimal.ZERO;

    @Column(name = "metoda_e_pageses", nullable = false, length = 1)
    private String metodaEPageses;

    @Generated(event = EventType.INSERT)
    @Column(name = "data_e_aprovimit", nullable = false, insertable = false, updatable = false)
    private LocalDateTime dataEAprovimit;

    @Column(name = "data_e_planifikuar_e_kthimit")
    private LocalDate dataEPlanifikuarEKthimit;

    // Amount repaid so far
    @Column(name = "paguar", nullable = false, precision = 18, scale = 2)
    private BigDecimal paguar = BigDecimal.ZERO;

    @Column(name = "statusi", nullable = false, length = 1)
    private String statusi = "w";

    @Column(name = "pershkrimi", length = 500)
    private String pershkrimi;

    @Column(name = "data_e_perfundimit")
    private LocalDateTime dataEPerfundimit;

    @Column(name = "data_e_shtyrjes")
    private LocalDate dataEShtyrjes;

    @Column(name = "pershkrimi_i_shtyrjes", length = 500)
    private String pershkrimiIShtyrjes;

    @Column(name = "data_e_anulimit")
    private LocalDateTime dataEAnulimit;

    @Column(name = "pershkrimi_i_anulimit", length = 500)
    private String pershkrimiIAnulimit;

    public Borxhi() {}

    public Long getId() {
        return id;
    }

    public puntori getPuntori() {
        return puntori;
    }

    public void setPuntori(puntori puntori) {
        this.puntori = puntori;
    }

    public menaxheri getMenaxheri() {
        return menaxheri;
    }

    public void setMenaxheri(menaxheri menaxheri) {
        this.menaxheri = menaxheri;
    }

    public Kerkesa getKerkesa() {
        return kerkesa;
    }

    public void setKerkesa(Kerkesa kerkesa) {
        this.kerkesa = kerkesa;
    }

    public BigDecimal getShuma() {
        return shuma;
    }

    public void setShuma(BigDecimal shuma) {
        this.shuma = shuma;
    }

    public String getMetodaEPageses() {
        return metodaEPageses;
    }

    public void setMetodaEPageses(String metodaEPageses) {
        this.metodaEPageses = metodaEPageses;
    }

    public LocalDateTime getDataEAprovimit() {
        return dataEAprovimit;
    }

    public LocalDate getDataEPlanifikuarEKthimit() {
        return dataEPlanifikuarEKthimit;
    }

    public void setDataEPlanifikuarEKthimit(LocalDate dataEPlanifikuarEKthimit) {
        this.dataEPlanifikuarEKthimit = dataEPlanifikuarEKthimit;
    }

    public BigDecimal getPaguar() {
        return paguar;
    }

    public void setPaguar(BigDecimal paguar) {
        this.paguar = paguar;
    }

    public String getStatusi() {
        return statusi;
    }

    public void setStatusi(String statusi) {
        this.statusi = statusi;
    }

    public String getPershkrimi() {
        return pershkrimi;
    }

    public void setPershkrimi(String pershkrimi) {
        this.pershkrimi = pershkrimi;
    }

    public LocalDateTime getDataEPerfundimit() {
        return dataEPerfundimit;
    }

    public void setDataEPerfundimit(LocalDateTime dataEPerfundimit) {
        this.dataEPerfundimit = dataEPerfundimit;
    }

    public LocalDate getDataEShtyrjes() {
        return dataEShtyrjes;
    }

    public void setDataEShtyrjes(LocalDate dataEShtyrjes) {
        this.dataEShtyrjes = dataEShtyrjes;
    }

    public String getPershkrimiIShtyrjes() {
        return pershkrimiIShtyrjes;
    }

    public void setPershkrimiIShtyrjes(String pershkrimiIShtyrjes) {
        this.pershkrimiIShtyrjes = pershkrimiIShtyrjes;
    }

    public LocalDateTime getDataEAnulimit() {
        return dataEAnulimit;
    }

    public void setDataEAnulimit(LocalDateTime dataEAnulimit) {
        this.dataEAnulimit = dataEAnulimit;
    }

    public String getPershkrimiIAnulimit() {
        return pershkrimiIAnulimit;
    }

    public void setPershkrimiIAnulimit(String pershkrimiIAnulimit) {
        this.pershkrimiIAnulimit = pershkrimiIAnulimit;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        Borxhi other = (Borxhi) o;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
