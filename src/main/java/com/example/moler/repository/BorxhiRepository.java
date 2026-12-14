package com.example.moler.repository;

import com.example.moler.model.Borxhi;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BorxhiRepository extends JpaRepository<Borxhi, Long> {

    // The worker, the manager and the request are loaded in the same query for the response

    @EntityGraph(attributePaths = {"puntori", "menaxheri", "kerkesa"})
    Optional<Borxhi> findWithPuntoriById(Long id);

    @EntityGraph(attributePaths = {"puntori", "menaxheri", "kerkesa"})
    List<Borxhi> findAllByOrderByDataEAprovimitDescIdDesc();

    @EntityGraph(attributePaths = {"puntori", "menaxheri", "kerkesa"})
    List<Borxhi> findByPuntori_IdOrderByDataEAprovimitDescIdDesc(Long idPuntorit);

    // A worker's debts recorded in [nga, deri), cancelled ones left out (worker report)
    @EntityGraph(attributePaths = {"menaxheri", "kerkesa"})
    @Query("""
        SELECT b FROM Borxhi b
        WHERE b.puntori.id = :idPuntorit
          AND b.statusi <> 'c'
          AND b.dataEAprovimit >= :nga
          AND b.dataEAprovimit < :deri
        ORDER BY b.dataEAprovimit DESC, b.id DESC
    """)
    List<Borxhi> findTeMuajitPaTeAnuluara(
            @Param("idPuntorit") Long idPuntorit,
            @Param("nga") LocalDateTime nga,
            @Param("deri") LocalDateTime deri
    );

    // Is the request already used by a debt with another status than the given one ("c")?
    boolean existsByKerkesa_IdAndStatusiNot(Long idKerkeses, String statusi);

    // Same, leaving out the debt being edited
    boolean existsByKerkesa_IdAndStatusiNotAndIdNot(Long idKerkeses, String statusi, Long id);
}
