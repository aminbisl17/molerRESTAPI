package com.example.moler.repository;

import com.example.moler.model.Tatim;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface TatimRepository extends JpaRepository<Tatim, Long> {

    // Rates of one type valid on the given date; TAP brackets lowest first
    @Query("""
            SELECT t FROM Tatim t
            WHERE t.lloji = :lloji
              AND t.dataFillimit <= :data
              AND (t.dataMbarimit IS NULL OR t.dataMbarimit >= :data)
            ORDER BY t.kufiriPoshtem ASC NULLS FIRST
            """)
    List<Tatim> findValideNeDate(@Param("lloji") String lloji, @Param("data") LocalDate data);
}
