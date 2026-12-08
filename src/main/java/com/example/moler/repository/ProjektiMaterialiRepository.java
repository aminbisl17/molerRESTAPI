
package com.example.moler.repository;

import com.example.moler.model.ProjektiMateriali;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjektiMaterialiRepository extends JpaRepository<ProjektiMateriali, Long> {

    List<ProjektiMateriali> findByProjekti_Id(Long idProjekti);

    // Financial report: material cost (sasia x locked price) per completed project.
    // Row: [idProjektit, kosto]
    @Query("""
        SELECT pm.projekti.id, COALESCE(SUM(pm.sasia * pm.cmimiNeMomentinEPerdorimit), 0)
        FROM ProjektiMateriali pm
        WHERE pm.projekti.statusi = 'cm'
        GROUP BY pm.projekti.id
    """)
    List<Object[]> findKostoMaterialevePerProjektPerfunduar();
}
