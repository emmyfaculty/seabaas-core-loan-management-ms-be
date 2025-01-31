package com.bazaratech.seabaas.repository.cams;

import com.bazaratech.seabaas.model.cams.Accounts;
import com.bazaratech.seabaas.model.cams.DailyOperatingBalances;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface DailyOperatingBalanceRepository extends JpaRepository<DailyOperatingBalances, Long> {

    List<DailyOperatingBalances> findAllByAccountNo(String accountNo);

}
