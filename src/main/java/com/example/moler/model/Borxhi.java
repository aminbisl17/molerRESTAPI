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

    @Column(name = "shuma", nullable = false, precision = 18, scale = 2)
    private BigDecimal shuma = BigDecimal.ZERO;

    @Column(name = "metoda_e_pageses", nullable = false, length = 1)
    private String metodaEPageses;

    @Generated(event = EventType.INSERT)
    @Column(name = "data_e_aprovimit", nullable = false, insertable = false, updatable = false)
    private LocalDateTime dataEAprovimit;

    @Column(name = "data_e_planifikuar_e_kthimit")
    private LocalDate dataEPlanifikuarEKthimit;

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
