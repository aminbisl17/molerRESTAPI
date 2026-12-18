package com.example.moler.repository;

import com.example.moler.model.VerifikimiOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface VerifikimiOtpRepository extends JpaRepository<VerifikimiOtp, Long> {

    // Newest code of this user, number and purpose that isn't used yet
    Optional<VerifikimiOtp>
    findFirstByNumriTelefonitAndQellimiAndLlojiPerdoruesitAndIdPerdoruesitAndDataPerdorimitIsNullOrderByIdDesc(
            String numriTelefonit, String qellimi, String llojiPerdoruesit, Long idPerdoruesit);

    // Last code sent to this number for this purpose (resend wait)
    Optional<VerifikimiOtp> findFirstByNumriTelefonitAndQellimiOrderByIdDesc(
            String numriTelefonit, String qellimi);

    long countByNumriTelefonitAndQellimiAndDataKrijimitAfter(
            String numriTelefonit, String qellimi, LocalDateTime pas);

    long countByLlojiPerdoruesitAndIdPerdoruesitAndQellimiAndDataKrijimitAfter(
            String llojiPerdoruesit, Long idPerdoruesit, String qellimi, LocalDateTime pas);

    // A new code replaces the user's older open codes for the same purpose
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VerifikimiOtp o set o.dataPerdorimit = :tani
            where o.llojiPerdoruesit = :lloji and o.idPerdoruesit = :id
              and o.qellimi = :qellimi and o.dataPerdorimit is null
            """)
    int anuloKodetEHapura(@Param("lloji") String lloji, @Param("id") Long id,
                          @Param("qellimi") String qellimi, @Param("tani") LocalDateTime tani);

    // Takes one attempt atomically: 0 rows = no attempts left (or already used)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VerifikimiOtp o set o.tentativat = o.tentativat + 1
            where o.id = :id and o.tentativat < :max and o.dataPerdorimit is null
            """)
    int merrTentative(@Param("id") Long id, @Param("max") int max);

    // Marks the code used once: 0 rows = someone used it first
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VerifikimiOtp o set o.dataPerdorimit = :tani
            where o.id = :id and o.dataPerdorimit is null
            """)
    int shenoSiTePerdorur(@Param("id") Long id, @Param("tani") LocalDateTime tani);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from VerifikimiOtp o where o.dataKrijimit < :kufiri")
    int fshiTeVjetrat(@Param("kufiri") LocalDateTime kufiri);
}
