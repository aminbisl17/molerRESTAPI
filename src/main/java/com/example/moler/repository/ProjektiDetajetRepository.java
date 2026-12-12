package com.example.moler.repository;

import com.example.moler.model.projektidetajet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ProjektiDetajetRepository
        extends JpaRepository<projektidetajet, Long> {

    Optional<projektidetajet> findByProjektiId(Long projektiId);

    // Sum of e_paguar (amount paid by the clients) for projects with the given status completed in [nga, deri)
    @Query("""
        SELECT COALESCE(SUM(d.ePaguar), 0)
        FROM projektidetajet d
        WHERE d.projekti.statusi = :statusi
          AND d.ditaPerfundimit >= :nga
          AND d.ditaPerfundimit < :deri
        """)
    BigDecimal sumEPaguarByProjektiStatusiAndPeriudha(
            @Param("statusi") String statusi,
            @Param("nga") LocalDateTime nga,
            @Param("deri") LocalDateTime deri
    );

    // Financial report: completed projects (statusi = 'cm') with project and client, newest first
    @Query("""
        SELECT d FROM projektidetajet d
        JOIN FETCH d.projekti p
        LEFT JOIN FETCH p.klienti
        WHERE p.statusi = 'cm'
        ORDER BY d.ditaPerfundimit DESC, p.id DESC
        """)
    List<projektidetajet> findPerfunduara();

    // Same, only projects completed in [nga, deri)
    @Query("""
        SELECT d FROM projektidetajet d
        JOIN FETCH d.projekti p
        LEFT JOIN FETCH p.klienti
        WHERE p.statusi = 'cm'
          AND d.ditaPerfundimit >= :nga
          AND d.ditaPerfundimit < :deri
        ORDER BY d.ditaPerfundimit DESC, p.id DESC
        """)
    List<projektidetajet> findPerfunduaraNePeriudhe(
            @Param("nga") LocalDateTime nga,
            @Param("deri") LocalDateTime deri
    );

    // Client debts: completed projects not fully paid (e_paguar < pagesa), newest completion first
    @Query("""
        SELECT d FROM projektidetajet d
        JOIN FETCH d.projekti p
        JOIN FETCH p.klienti
        WHERE p.statusi = 'cm'
          AND d.pagesa > d.ePaguar
        ORDER BY d.ditaPerfundimit DESC, p.id DESC
        """)
    List<projektidetajet> findMeBorxh();

    // Same, for one client
    @Query("""
        SELECT d FROM projektidetajet d
        JOIN FETCH d.projekti p
        JOIN FETCH p.klienti k
        WHERE p.statusi = 'cm'
          AND d.pagesa > d.ePaguar
          AND k.id = :idKlientit
        ORDER BY d.ditaPerfundimit DESC, p.id DESC
        """)
    List<projektidetajet> findMeBorxhByKlienti(@Param("idKlientit") Long idKlientit);
}
