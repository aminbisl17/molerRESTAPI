package com.example.moler.repository;

import com.example.moler.model.Borxhi;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BorxhiRepository extends JpaRepository<Borxhi, Long> {

    // The worker and the manager are loaded in the same query for the response

    @EntityGraph(attributePaths = {"puntori", "menaxheri"})
    Optional<Borxhi> findWithPuntoriById(Long id);

    @EntityGraph(attributePaths = {"puntori", "menaxheri"})
    List<Borxhi> findAllByOrderByDataEAprovimitDescIdDesc();

    @EntityGraph(attributePaths = {"puntori", "menaxheri"})
    List<Borxhi> findByPuntori_IdOrderByDataEAprovimitDescIdDesc(Long idPuntorit);
}
