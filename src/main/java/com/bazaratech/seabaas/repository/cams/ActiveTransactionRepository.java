package com.bazaratech.seabaas.repository.cams;

import com.bazaratech.seabaas.model.cams.ActiveTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface ActiveTransactionRepository extends JpaRepository<ActiveTransaction, Integer> {
/*
    @Query("SELECT a FROM ActiveTransaction a " +
            "WHERE (a.accountNo = :accountNo) " +
            "AND (a.tranDate >= :startDate) " +
            "AND (a.tranDate <= :endDate) " +
            "AND (:transactionType IS NULL OR a.transactionType = :transactionType)")
    List<ActiveTransaction> fetchAllTransactionsByDateRangeAndAccountNo2(
            @Param("accountNo") String accountNo,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("transactionType") String transactionType
    );
 */
    @Query(value = """
        SELECT a.* 
        FROM public."ActiveTransaction" a
        WHERE a."ACCOUNT_NO" = :accountNo
        AND a."TRAN_DATE" BETWEEN :startDate AND :endDate
        AND (a."TRANSACTION_TYPE" = :transactionType OR a."TRANSACTION_TYPE" IS NULL)
        """,
            nativeQuery = true)
    List<ActiveTransaction> fetchAllTransactionsByDateRangeAndAccountNo(
            @Param("accountNo") String accountNo,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("transactionType") String transactionType
    );
}
