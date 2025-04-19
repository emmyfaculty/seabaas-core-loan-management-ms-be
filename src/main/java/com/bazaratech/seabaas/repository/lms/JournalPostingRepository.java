package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.model.lms.JournalPostingModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface JournalPostingRepository extends JpaRepository<JournalPostingModel, UUID> {
    Optional<JournalPostingModel> findByRequestId(String requestId);

    @Query("SELECT r FROM JournalPostingModel r " +
            "WHERE r.loanAccount = :loanAccount  AND r.transactionType = :transactionType ")
    Optional<JournalPostingModel> findByLoanAccountAndTransactionType(@Param("loanAccount") String loanAccount,
                                                                      @Param("transactionType") String transactionType);




}
