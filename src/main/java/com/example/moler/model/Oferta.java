package com.example.moler.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.hibernate.Hibernate;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * An offer (price quote) a manager prepares for a client.
 * The table is created by SQL in every tenant schema (no schema here: the
 * tenant connection picks it). Deleting the manager or the client deletes
 * their offers in the DB (ON DELETE CASCADE); data_krijimit is set by the DB.
 */
@Entity
@Table(name = "ofertat")
public class Oferta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "id_menaxherit")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private menaxheri menaxheri;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "id_klientit")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private klienti klienti;

    @NotBlank
    @Size(max = 255)
    @Column(name = "lokacioni", nullable = false, length = 255)
    private String lokacioni;

    // m2, e.g. 150 or 150.5
    @NotNull
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    @Column(name = "siperfaqja", nullable = false, precision = 10, scale = 2)
    private BigDecimal siperfaqja;

    @Size(max = 255)
    @Column(name = "ambienti", length = 255)
    private String ambienti;

    // Optional free text, no length limit (NVARCHAR(MAX))
    @Column(name = "pershkrimi", columnDefinition = "NVARCHAR(MAX)")
    private String pershkrimi;

    @NotNull
    @Digits(integer = 16, fraction = 2)
    @Column(name = "pagesa", nullable = false, precision = 18, scale = 2)
    private BigDecimal pagesa;

    @Column(name = "TVSH")
    private Integer tvsh;

    @Generated(event = EventType.INSERT)
    @Column(name = "data_krijimit", nullable = false, insertable = false, updatable = false)
    private LocalDateTime dataKrijimit;

    public Oferta() {}

    public Long getId() {
        return id;
    }

    public menaxheri getMenaxheri() {
        return menaxheri;
    }

    public void setMenaxheri(menaxheri menaxheri) {
        this.menaxheri = menaxheri;
    }

    public klienti getKlienti() {
        return klienti;
    }

    public void setKlienti(klienti klienti) {
        this.klienti = klienti;
    }

    public String getLokacioni() {
        return lokacioni;
    }

    public void setLokacioni(String lokacioni) {
        this.lokacioni = lokacioni;
    }

    public BigDecimal getSiperfaqja() {
        return siperfaqja;
    }

    public void setSiperfaqja(BigDecimal siperfaqja) {
        this.siperfaqja = siperfaqja;
    }

    public String getAmbienti() {
        return ambienti;
    }

    public void setAmbienti(String ambienti) {
        this.ambienti = ambienti;
    }

    public String getPershkrimi() {
        return pershkrimi;
    }

    public void setPershkrimi(String pershkrimi) {
        this.pershkrimi = pershkrimi;
    }

    public BigDecimal getPagesa() {
        return pagesa;
    }

    public void setPagesa(BigDecimal pagesa) {
        this.pagesa = pagesa;
    }

    public Integer getTvsh() {
        return tvsh;
    }

    public void setTvsh(Integer tvsh) {
        this.tvsh = tvsh;
    }

    public LocalDateTime getDataKrijimit() {
        return dataKrijimit;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        Oferta other = (Oferta) o;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
