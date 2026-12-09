package com.example.moler.model;

import jakarta.persistence.*;
import org.hibernate.Hibernate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A worker's payment for one month (table pagesat_puntoreve, in every tenant schema).
 * One row per worker per month (UQ_pagesat_puntoreve_puntori_muaji); muaji is always
 * stored as the first day of the month. data_leshimit is set by the DB default.
 * The FK to puntori has no cascade: a worker with payments can't be deleted.
 * menaxheri (optional) is the manager the payment is linked to; FK without cascade.
 */
@Entity
@Table(name = "pagesat_puntoreve")
public class PagesaPuntorit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_puntorit", nullable = false, updatable = false)
    private puntori puntori;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "id_menaxherit")
    private menaxheri menaxheri;

    @Column(name = "pershkrimi", length = 500)
    private String pershkrimi;

    @Column(name = "muaji", nullable = false, updatable = false)
    private LocalDate muaji;

    @Column(name = "pagesa_bruto", nullable = false, precision = 18, scale = 2)
    private BigDecimal pagesaBruto;

    @Column(name = "TAP", precision = 18, scale = 2)
    private BigDecimal tap;

    @Column(name = "kontributi_pensionit")
    private Integer kontributiPensionit;

    @Generated(event = EventType.INSERT)
    @Column(name = "data_leshimit", nullable = false, insertable = false, updatable = false)
    private LocalDateTime dataLeshimit;

    public PagesaPuntorit() {}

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

    public String getPershkrimi() {
        return pershkrimi;
    }

    public void setPershkrimi(String pershkrimi) {
        this.pershkrimi = pershkrimi;
    }

    public LocalDate getMuaji() {
        return muaji;
    }

    public void setMuaji(LocalDate muaji) {
        this.muaji = muaji;
    }

    public BigDecimal getPagesaBruto() {
        return pagesaBruto;
    }

    public void setPagesaBruto(BigDecimal pagesaBruto) {
        this.pagesaBruto = pagesaBruto;
    }

    public BigDecimal getTap() {
        return tap;
    }

    public void setTap(BigDecimal tap) {
        this.tap = tap;
    }

    public Integer getKontributiPensionit() {
        return kontributiPensionit;
    }

    public void setKontributiPensionit(Integer kontributiPensionit) {
        this.kontributiPensionit = kontributiPensionit;
    }

    public LocalDateTime getDataLeshimit() {
        return dataLeshimit;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        PagesaPuntorit other = (PagesaPuntorit) o;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
