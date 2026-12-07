
package com.example.moler.repository;

import com.example.moler.model.ProjektiPrezencaPuntoret;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjektiPrezencaPuntoretRepository
        extends JpaRepository<ProjektiPrezencaPuntoret, Long> {

    List<ProjektiPrezencaPuntoret> findByProjekti_Id(Long idProjekti);

    List<ProjektiPrezencaPuntoret> findAllByPuntori_IdAndProjekti_StatusiProjektitAndProjekti_StatusiNot(
            Long idPuntorit,
            String statusiProjektit,
            String statusi
    );
}
