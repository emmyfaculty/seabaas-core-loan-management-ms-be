package com.bazaratech.seabaas.repository.cams;

import com.bazaratech.seabaas.model.cams.Accounts;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;

@Repository
public interface AccountsRepository extends
        JpaRepository<Accounts, Long> {
    Accounts findByACCOUNT_NOAndHAS_OVERDRAFTAndCLEARED_BALANCEIsLessThan(String accountNumber, Boolean hasOverdraft,
                                                                BigDecimal clearedBalance);
}
