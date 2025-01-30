package com.bazaratech.seabaas.repository.cams;

import com.bazaratech.seabaas.model.cams.Accounts;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface AccountsRepository extends
        JpaRepository<Accounts, Integer> {
    Accounts findByAccountNoAndHasOverdraftAndClearedBalanceIsLessThan(String accountNo, Boolean hasOverdraft,
                                                                       BigDecimal clearedBalance);

    @Query("SELECT a.accountNo FROM Accounts a WHERE a.replicatedFrom = :replicatedFrom AND a.getBranchCodeOfApprover = :getBranchCodeOfApprover")
    Optional<String> findAccountNumberByReplicatedFromAndBranchCode(
            @Param("replicatedFrom") String replicatedFrom,
            @Param("branchCode") String branchCode);

}
