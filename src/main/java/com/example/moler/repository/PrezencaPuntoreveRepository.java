package com.example.moler.repository;

import com.example.moler.model.prezencapuntoreve;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PrezencaPuntoreveRepository
        extends JpaRepository<prezencapuntoreve, Long> {

    boolean existsByPuntori_IdAndDita(
            Long idPuntorit,
            LocalDate dita
    );

    // One attendance per worker per day
    Optional<prezencapuntoreve> findByPuntori_IdAndDita(
            Long idPuntorit,
            LocalDate dita
    );

    // Latest attendance day that includes at least one non-completed project
    @Query("""
        SELECT MAX(p.dita)
        FROM prezencapuntoreve p
        JOIN p.detajet d
        WHERE p.puntori.id = :idPuntorit
          AND d.projekti.statusi <> 'c'
    """)
    LocalDate findLatestDitaByPuntoriId(
            @Param("idPuntorit") Long idPuntorit
    );

    // Project ids of the worker's VERIFIED attendance on the given day, excluding completed projects
    @Query("""
        SELECT DISTINCT d.projekti.id
        FROM PrezencaPuntoreveDetajet d
        WHERE d.prezenca.puntori.id = :idPuntorit
          AND d.prezenca.dita = :dita
          AND d.prezenca.statusi = 'v'
          AND d.projekti.statusi <> 'c'
    """)
    List<Long> findLatestProjektetByPuntoriId(
            @Param("idPuntorit") Long idPuntorit,
            @Param("dita") LocalDate dita
    );

    // Unverified attendance that includes at least one project this manager is responsible for
    @Query("""
        SELECT DISTINCT p
        FROM prezencapuntoreve p
        JOIN FETCH p.puntori pu
        JOIN FETCH p.detajet d
        LEFT JOIN FETCH d.projekti
        WHERE p.statusi = 'nv'
          AND EXISTS (
              SELECT 1
              FROM PrezencaPuntoreveDetajet d2, ProjektiPrezencaMenaxheret m
              WHERE d2.prezenca = p
                AND m.projekti = d2.projekti
                AND m.menaxheri.id = :idMenaxherit
          )
        ORDER BY p.dita DESC, pu.id
    """)
    List<prezencapuntoreve> findPaVerifikuaraByMenaxheriId(
            @Param("idMenaxherit") Long idMenaxherit
    );

    // Number of unverified attendance that includes at least one of this manager's projects
    @Query("""
        SELECT COUNT(p)
        FROM prezencapuntoreve p
        WHERE p.statusi = 'nv'
          AND EXISTS (
              SELECT 1
              FROM PrezencaPuntoreveDetajet d, ProjektiPrezencaMenaxheret m
              WHERE d.prezenca = p
                AND m.projekti = d.projekti
                AND m.menaxheri.id = :idMenaxherit
          )
    """)
    long countPaVerifikuaraByMenaxheriId(
            @Param("idMenaxherit") Long idMenaxherit
    );

    // Managers who have at least one attendance waiting for verification (on one of their projects)
    @Query("""
        SELECT DISTINCT m.menaxheri.id
        FROM prezencapuntoreve p, PrezencaPuntoreveDetajet d, ProjektiPrezencaMenaxheret m
        WHERE p.statusi = 'nv'
          AND d.prezenca = p
          AND m.projekti = d.projekti
    """)
    List<Long> findMenaxheriIdsMePaVerifikuara();

    // A worker's attendance in one status between two days (inclusive)
    List<prezencapuntoreve> findByPuntori_IdAndStatusiAndDitaBetween(
            Long idPuntorit,
            String statusi,
            LocalDate nga,
            LocalDate deri
    );

    // All attendance (any status) that includes at least one of this manager's projects
    @Query("""
        SELECT DISTINCT p
        FROM prezencapuntoreve p
        JOIN FETCH p.puntori pu
        JOIN FETCH p.detajet d
        LEFT JOIN FETCH d.projekti
        WHERE EXISTS (
              SELECT 1
              FROM PrezencaPuntoreveDetajet d2, ProjektiPrezencaMenaxheret m
              WHERE d2.prezenca = p
                AND m.projekti = d2.projekti
                AND m.menaxheri.id = :idMenaxherit
          )
        ORDER BY p.dita DESC, pu.id
    """)
    List<prezencapuntoreve> findAllByMenaxheriId(
            @Param("idMenaxherit") Long idMenaxherit
    );

    // One worker's attendance in the given statuses, limited to this manager's projects
    @Query("""
        SELECT DISTINCT p
        FROM prezencapuntoreve p
        JOIN FETCH p.puntori pu
        JOIN FETCH p.detajet d
        LEFT JOIN FETCH d.projekti
        WHERE pu.id = :idPuntorit
          AND p.statusi IN :statuset
          AND EXISTS (
              SELECT 1
              FROM PrezencaPuntoreveDetajet d2, ProjektiPrezencaMenaxheret m
              WHERE d2.prezenca = p
                AND m.projekti = d2.projekti
                AND m.menaxheri.id = :idMenaxherit
          )
        ORDER BY p.dita DESC
    """)
    List<prezencapuntoreve> findByPuntoriIdAndMenaxheriIdAndStatusiIn(
            @Param("idPuntorit") Long idPuntorit,
            @Param("idMenaxherit") Long idMenaxherit,
            @Param("statuset") List<String> statuset
    );

    // One worker's attendance in the given statuses, across all projects
    @Query("""
        SELECT DISTINCT p
        FROM prezencapuntoreve p
        JOIN FETCH p.puntori pu
        JOIN FETCH p.detajet d
        LEFT JOIN FETCH d.projekti
        WHERE pu.id = :idPuntorit
          AND p.statusi IN :statuset
        ORDER BY p.dita DESC
    """)
    List<prezencapuntoreve> findByPuntoriIdAndStatusiIn(
            @Param("idPuntorit") Long idPuntorit,
            @Param("statuset") List<String> statuset
    );

    // Monthly report: per worker, verified days (half day = 0.5) and the sum of pagesa_sot
    // in [nga, deri]. Active workers always appear; inactive ones only if they worked.
    // Row: [id, emri, mbiemri, ditetEPunes, shuma]
    @Query("""
        SELECT pu.id, pu.emri, pu.mbiemri,
               COALESCE(SUM(CASE WHEN p.llojiOrarit = 'h' THEN 0.5
                                 WHEN p.id IS NOT NULL THEN 1.0
                                 ELSE 0.0 END), 0.0),
               COALESCE(SUM(p.pagesaSot), 0)
        FROM puntori pu
        LEFT JOIN prezencapuntoreve p
               ON p.puntori = pu
              AND p.statusi = 'v'
              AND p.dita BETWEEN :nga AND :deri
        WHERE pu.statusi = 'a' OR p.id IS NOT NULL
        GROUP BY pu.id, pu.emri, pu.mbiemri
        ORDER BY pu.emri, pu.mbiemri, pu.id
    """)
    List<Object[]> findRaportiMujor(
            @Param("nga") LocalDate nga,
            @Param("deri") LocalDate deri
    );

    // Verified attendance of all workers in [nga, deri], with worker and projects,
    // ordered by worker name, then day (GET /prezenca/raporti-puntoreve)
    @Query("""
        SELECT DISTINCT p
        FROM prezencapuntoreve p
        JOIN FETCH p.puntori pu
        LEFT JOIN FETCH p.detajet d
        LEFT JOIN FETCH d.projekti
        WHERE p.statusi = 'v'
          AND p.dita BETWEEN :nga AND :deri
        ORDER BY pu.emri, pu.mbiemri, pu.id, p.dita
    """)
    List<prezencapuntoreve> findVerifikuaraMeDetajeNeInterval(
            @Param("nga") LocalDate nga,
            @Param("deri") LocalDate deri
    );

    // Verified days and gross pay per worker and month, only days before the given one
    // (earlier unpaid months in GET /prezenca/raporti-puntoreve). Newest month first.
    // Row: [idPuntorit, emri, mbiemri, pozita, viti, muaji, ditetEPunes, shuma]
    @Query("""
        SELECT pu.id, pu.emri, pu.mbiemri, pu.pozita, YEAR(p.dita), MONTH(p.dita),
               SUM(CASE WHEN p.llojiOrarit = 'h' THEN 0.5 ELSE 1.0 END),
               COALESCE(SUM(p.pagesaSot), 0)
        FROM prezencapuntoreve p
        JOIN p.puntori pu
        WHERE p.statusi = 'v'
          AND p.dita < :para
        GROUP BY pu.id, pu.emri, pu.mbiemri, pu.pozita, YEAR(p.dita), MONTH(p.dita)
        ORDER BY YEAR(p.dita) DESC, MONTH(p.dita) DESC, pu.emri, pu.mbiemri, pu.id
    """)
    List<Object[]> findPagatMujorePara(@Param("para") LocalDate para);

    // Of the given ids, the attendance that includes at least one of this manager's projects
    @Query("""
        SELECT p
        FROM prezencapuntoreve p
        WHERE p.id IN :ids
          AND EXISTS (
              SELECT 1
              FROM PrezencaPuntoreveDetajet d, ProjektiPrezencaMenaxheret m
              WHERE d.prezenca = p
                AND m.projekti = d.projekti
                AND m.menaxheri.id = :idMenaxherit
          )
    """)
    List<prezencapuntoreve> findByIdInAndMenaxheriId(
            @Param("ids") List<Long> ids,
            @Param("idMenaxherit") Long idMenaxherit
    );

    // Financial report: verified attendance that touches at least one completed project,
    // one row per project worked that day (so a day split over 2 projects gives 2 rows).
    // Row: [idPrezences, pagesaSot, idProjektit]
    @Query("""
        SELECT p.id, p.pagesaSot, pr.id
        FROM PrezencaPuntoreveDetajet d
        JOIN d.prezenca p
        JOIN d.projekti pr
        WHERE p.statusi = 'v'
          AND EXISTS (
              SELECT 1
              FROM PrezencaPuntoreveDetajet d2
              WHERE d2.prezenca = p
                AND d2.projekti.statusi = 'cm'
          )
    """)
    List<Object[]> findPagesatPerProjektPerfunduar();
}
