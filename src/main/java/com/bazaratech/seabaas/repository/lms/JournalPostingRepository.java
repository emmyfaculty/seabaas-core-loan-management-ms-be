package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.JournalPostingModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface JournalPostingRepository extends JpaRepository<JournalPostingModel, UUID> {
    Optional<JournalPostingModel> findByRequestId(String requestId);

    @Query("SELECT r FROM JournalPostingModel r " +
            "WHERE r.loanAccount = :loanAccount  AND r.transactionType = :transactionType " +
            "AND r.paymentStatus = :paymentStatus ")
    Optional<JournalPostingModel> findByLoanAccountAndTransactionTypeAndPaymentStatus(@Param("loanAccount") String loanAccount,
                                                                                      @Param("transactionType") String transactionType,
                                                                                      @Param("paymentStatus") String paymentStatus);




}
