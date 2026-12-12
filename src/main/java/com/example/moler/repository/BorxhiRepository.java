package com.example.moler.repository;

import com.example.moler.model.Borxhi;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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

    // Is the request already used by a debt with another status than the given one ("c")?
    boolean existsByKerkesa_IdAndStatusiNot(Long idKerkeses, String statusi);

    // Same, leaving out the debt being edited
    boolean existsByKerkesa_IdAndStatusiNotAndIdNot(Long idKerkeses, String statusi, Long id);
}
