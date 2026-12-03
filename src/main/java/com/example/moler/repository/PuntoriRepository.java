package com.example.moler.repository;

import com.example.moler.model.puntori;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PuntoriRepository extends JpaRepository<puntori, Long> {

    Optional<puntori> findByUsername(String username);

    boolean existsByNumriTelefonit(String numriTelefonit);

    boolean existsByNumriTelefonitAndIdNot(String numriTelefonit, Long id);

    boolean existsByUsername(String username);

    boolean existsByUsernameAndIdNot(String username, Long id);

    long countByStatusi(String statusi);
}