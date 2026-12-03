package com.example.moler.repository;

import com.example.moler.model.menaxheri;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MenaxheriRepository extends JpaRepository<menaxheri, Long> {

    Optional<menaxheri> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByNumriTelefonit(String numriTelefonit);
}