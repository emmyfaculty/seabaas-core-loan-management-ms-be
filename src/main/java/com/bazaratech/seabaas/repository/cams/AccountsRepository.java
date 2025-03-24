package com.bazaratech.seabaas.repository.cams;

import com.bazaratech.seabaas.model.cams.Accounts;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface AccountsRepository extends
        JpaRepository<Accounts, Integer> {
    Accounts findByAccountNoAndHasOverdraftAndClearedBalanceIsLessThan(String accountNo, Boolean hasOverdraft,
                                                                       BigDecimal clearedBalance);

    List<Accounts> findAllByAccountNo(String accountNo);

    @Query("SELECT a.accountNo FROM Accounts a WHERE a.replicatedFrom = :replicatedFrom AND a.branchCode = :branchCode")
    Optional<String> findAccountNumberByReplicatedFromAndBranchCode(
            @Param("replicatedFrom") String replicatedFrom,
            @Param("branchCode") String branchCode);

    @Query("SELECT COALESCE(SUM(a.clearedBalance), 0) FROM Accounts a WHERE a.accountNo IN :loanAccounts")
    BigDecimal getTotalClearBalance(@Param("loanAccounts") List<String> loanAccounts);

}
