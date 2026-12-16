package com.example.moler.repository;

import com.example.moler.model.puntori;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PuntoriRepository extends JpaRepository<puntori, Long> {

    Optional<puntori> findByUsername(String username);

    // Locks the worker's row until the transaction ends, so two payments for the same
    // worker are registered one after the other
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from puntori p where p.id = :id")
    Optional<puntori> findMeBllokimById(@Param("id") Long id);

    boolean existsByNumriTelefonit(String numriTelefonit);

    boolean existsByNumriTelefonitAndIdNot(String numriTelefonit, Long id);

    boolean existsByUsername(String username);

    boolean existsByUsernameAndIdNot(String username, Long id);

    long countByStatusi(String statusi);
}