package com.example.moler.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * One-time code sent to a phone (table verifikimi_otp, in every tenant schema).
 * qellimi: "NT" = ndrysho telefonin, "HF" = harruar fjalekalimin.
 * lloji_perdoruesit: "MN" = menaxheri, "PU" = puntori (id_perdoruesit points into that table, no FK).
 * Only the BCrypt hash of the code is stored. All dates are set by OtpService (Europe/Skopje),
 * never by the DB. data_perdorimit set = used or replaced by a newer code.
 */
@Entity
@Table(name = "verifikimi_otp")
public class VerifikimiOtp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numri_telefonit", nullable = false, length = 20)
    private String numriTelefonit;

    @Column(name = "qellimi", nullable = false, length = 2, columnDefinition = "char(2)")
    private String qellimi;

    @Column(name = "lloji_perdoruesit", nullable = false, length = 2, columnDefinition = "char(2)")
    private String llojiPerdoruesit;

    @Column(name = "id_perdoruesit", nullable = false)
    private Long idPerdoruesit;

    @Column(name = "kodi_hash", nullable = false, length = 255)
    private String kodiHash;

    @Column(name = "tentativat", nullable = false)
    private int tentativat;

    @Column(name = "data_krijimit", nullable = false)
    private LocalDateTime dataKrijimit;

    @Column(name = "data_skadimit", nullable = false)
    private LocalDateTime dataSkadimit;

    @Column(name = "data_perdorimit")
    private LocalDateTime dataPerdorimit;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNumriTelefonit() { return numriTelefonit; }
    public void setNumriTelefonit(String numriTelefonit) { this.numriTelefonit = numriTelefonit; }

    public String getQellimi() { return qellimi; }
    public void setQellimi(String qellimi) { this.qellimi = qellimi; }

    public String getLlojiPerdoruesit() { return llojiPerdoruesit; }
    public void setLlojiPerdoruesit(String llojiPerdoruesit) { this.llojiPerdoruesit = llojiPerdoruesit; }

    public Long getIdPerdoruesit() { return idPerdoruesit; }
    public void setIdPerdoruesit(Long idPerdoruesit) { this.idPerdoruesit = idPerdoruesit; }

    public String getKodiHash() { return kodiHash; }
    public void setKodiHash(String kodiHash) { this.kodiHash = kodiHash; }

    public int getTentativat() { return tentativat; }
    public void setTentativat(int tentativat) { this.tentativat = tentativat; }

    public LocalDateTime getDataKrijimit() { return dataKrijimit; }
    public void setDataKrijimit(LocalDateTime dataKrijimit) { this.dataKrijimit = dataKrijimit; }

    public LocalDateTime getDataSkadimit() { return dataSkadimit; }
    public void setDataSkadimit(LocalDateTime dataSkadimit) { this.dataSkadimit = dataSkadimit; }

    public LocalDateTime getDataPerdorimit() { return dataPerdorimit; }
    public void setDataPerdorimit(LocalDateTime dataPerdorimit) { this.dataPerdorimit = dataPerdorimit; }
}
