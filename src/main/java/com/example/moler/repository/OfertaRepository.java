package com.example.moler.repository;

import com.example.moler.model.Oferta;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OfertaRepository extends JpaRepository<Oferta, Long> {

    // Manager, client and project are loaded in the same query for the response

    @EntityGraph(attributePaths = {"menaxheri", "klienti", "projekti"})
    List<Oferta> findByKlienti_IdOrderByDataKrijimitDesc(Long idKlientit);

    @EntityGraph(attributePaths = {"menaxheri", "klienti", "projekti"})
    List<Oferta> findByProjekti_IdOrderByDataKrijimitDesc(Long idProjektit);

    // Latest offer of a project with the given status (used for the accepted offer, 'a')
    @EntityGraph(attributePaths = {"menaxheri", "klienti", "projekti"})
    Optional<Oferta> findFirstByProjekti_IdAndStatusiOrderByDataPranimitDescIdDesc(Long idProjektit, String statusi);

    @EntityGraph(attributePaths = {"menaxheri", "klienti", "projekti"})
    Optional<Oferta> findWithDetajetById(Long id);

    @EntityGraph(attributePaths = {"menaxheri", "klienti", "projekti"})
    Optional<Oferta> findByLinkToken(String linkToken);

    // --- Public link: conditional updates, safe against double taps ---
    // They clear the persistence context, so reload the offer afterwards
    // (the trigger sets data_pranimit / data_anulimit).

    /** Client accepts / rejects: only while d/s and not expired. Returns 0 if not allowed (anymore). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Oferta o
            set o.statusi = :statusi, o.pershkrimiAnulimit = :pershkrimiAnulimit
            where o.id = :id
              and o.statusi in ('d', 's')
              and (o.dataSkadimit is null or o.dataSkadimit > :tani)
            """)
    int pergjigjuNeLink(
            @Param("id") Long id,
            @Param("statusi") String statusi,
            @Param("pershkrimiAnulimit") String pershkrimiAnulimit,
            @Param("tani") LocalDateTime tani);

    /** d/s offer whose expiry date has passed -> e. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Oferta o
            set o.statusi = 'e'
            where o.id = :id
              and o.statusi in ('d', 's')
              and o.dataSkadimit is not null
              and o.dataSkadimit <= :tani
            """)
    int markoSkaduar(@Param("id") Long id, @Param("tani") LocalDateTime tani);

    /**
     * Links an accepted, still unlinked offer to a project (POST /projekti/create with idOferta).
     * Conditional, so two creates with the same offer can't both link it. Returns 0 if not allowed (anymore).
     * Doesn't touch statusi, so the status trigger leaves the dates alone.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Oferta o
            set o.projekti = :projekti
            where o.id = :id
              and o.projekti is null
              and o.statusi = 'a'
            """)
    int lidhMeProjektin(@Param("id") Long id, @Param("projekti") com.example.moler.model.projekti projekti);

    /** First view of the public page. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Oferta o set o.dataShikimit = :tani where o.id = :id and o.dataShikimit is null")
    int shenoShikimin(@Param("id") Long id, @Param("tani") LocalDateTime tani);
}
