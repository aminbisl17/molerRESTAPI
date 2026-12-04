package com.example.moler.repository;

import com.example.moler.model.Oferta;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OfertaRepository extends JpaRepository<Oferta, Long> {

    // Manager and client are loaded in the same query for the response

    @EntityGraph(attributePaths = {"menaxheri", "klienti"})
    List<Oferta> findByKlienti_IdOrderByDataKrijimitDesc(Long idKlientit);

    @EntityGraph(attributePaths = {"menaxheri", "klienti"})
    Optional<Oferta> findWithDetajetById(Long id);
}
