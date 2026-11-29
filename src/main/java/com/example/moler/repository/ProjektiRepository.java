
package com.example.moler.repository;

import com.example.moler.model.projekti;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjektiRepository extends JpaRepository<projekti, Long> {

    List<projekti> findByStatusi(String statusi);

    long countByStatusiIn(List<String> statuset);

    List<projekti> findByPrioriteti(String prioriteti);

    List<projekti> findByStatusiProjektit(String statusiProjektit);

    List<projekti> findByStatusiAndStatusiProjektit(
            String statusi,
            String statusiProjektit
    );

    List<projekti> findByEmriContainingIgnoreCase(String emri);

    // Load the client together with the projects (avoids one query per project)
    @Override
    @EntityGraph(attributePaths = "klienti")
    List<projekti> findAll();

    @EntityGraph(attributePaths = "klienti")
    List<projekti> findByKlienti_Id(Long idKlientit);

    boolean existsByKlienti_Id(Long idKlientit);
}
