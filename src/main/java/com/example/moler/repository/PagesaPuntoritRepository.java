package com.example.moler.repository;

import com.example.moler.model.PagesaPuntorit;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PagesaPuntoritRepository extends JpaRepository<PagesaPuntorit, Long> {

    // The worker and the manager are loaded in the same query for the response

    @EntityGraph(attributePaths = {"puntori", "menaxheri"})
    Optional<PagesaPuntorit> findWithPuntoriById(Long id);

    @EntityGraph(attributePaths = {"puntori", "menaxheri"})
    List<PagesaPuntorit> findByPuntori_IdOrderByMuajiDesc(Long idPuntorit);

    // Payments of many workers at once (workers report); puntori is only read for its id
    List<PagesaPuntorit> findByPuntori_IdInOrderByMuajiDesc(java.util.Collection<Long> idPuntoreve);

    // One worker's payments for one month (muaji = 1st of the month), manager loaded for the worker report
    @EntityGraph(attributePaths = {"menaxheri"})
    List<PagesaPuntorit> findByPuntori_IdAndMuajiOrderByIdDesc(Long idPuntorit, LocalDate muaji);

    boolean existsByPuntori_IdAndMuaji(Long idPuntorit, LocalDate muaji);
}
