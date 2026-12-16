package com.example.moler.repository;

import com.example.moler.model.PagesaPuntorit;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PagesaPuntoritRepository extends JpaRepository<PagesaPuntorit, Long> {

    // The worker and the manager are loaded in the same query for the response

    @EntityGraph(attributePaths = {"puntori", "menaxheri"})
    Optional<PagesaPuntorit> findWithPuntoriById(Long id);

    @EntityGraph(attributePaths = {"puntori", "menaxheri"})
    List<PagesaPuntorit> findByPuntori_IdOrderByMuajiDescIdDesc(Long idPuntorit);

    // Payments of many workers at once (workers report); puntori is only read for its id
    List<PagesaPuntorit> findByPuntori_IdInOrderByMuajiDescIdDesc(java.util.Collection<Long> idPuntoreve);

    // One worker's payments for one month (muaji = 1st of the month), manager loaded for the worker report
    @EntityGraph(attributePaths = {"menaxheri"})
    List<PagesaPuntorit> findByPuntori_IdAndMuajiOrderByIdDesc(Long idPuntorit, LocalDate muaji);

    // All workers' payments for one month (monthly report); puntori is only read for its id
    List<PagesaPuntorit> findByMuaji(LocalDate muaji);

    // Gross paid per worker and month, for months before the given one. Row: [idPuntorit, muaji, shuma]
    @Query("""
        SELECT p.puntori.id, p.muaji, SUM(p.pagesaBruto)
        FROM PagesaPuntorit p
        WHERE p.muaji < :para
        GROUP BY p.puntori.id, p.muaji
    """)
    List<Object[]> sumBrutoPerMuajPara(@Param("para") LocalDate para);

    // Same worker, month and gross amount registered in the last minute = double tap.
    // Uses the DB clock, like the default of data_leshimit (UTC on Azure, not local time).
    @Query(value = """
            SELECT COUNT(*) FROM pagesat_puntoreve
            WHERE id_puntorit = :idPuntorit AND muaji = :muaji AND pagesa_bruto = :pagesaBruto
              AND data_leshimit > DATEADD(SECOND, -60, SYSDATETIME())
            """, nativeQuery = true)
    int countTeNjejtaNeMinutenEFundit(@Param("idPuntorit") Long idPuntorit,
                                      @Param("muaji") LocalDate muaji,
                                      @Param("pagesaBruto") BigDecimal pagesaBruto);
}
