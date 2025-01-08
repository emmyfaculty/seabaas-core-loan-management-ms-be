package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.LoanCobDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Repository
public interface LoanCobDateRepository extends JpaRepository<LoanCobDate, UUID> {
    @Modifying
    @Transactional
    @Query("UPDATE LoanCobDate e SET e.cobDate = :newCobDate WHERE e.id = :id")
    void updateCobDateById(UUID id, LocalDate newCobDate);
}
