package com.bazaratech.seabaas.repository.cams;

import com.bazaratech.seabaas.model.cams.Accounts;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface AccountsRepository extends
        JpaRepository<Accounts, Integer> {
    Accounts findByAccountNoAndHasOverdraftAndClearedBalanceIsLessThan(String accountNo, Boolean hasOverdraft,
                                                                       BigDecimal clearedBalance);

    List<Accounts> findAllByAccountNo(String accountNo);

}
