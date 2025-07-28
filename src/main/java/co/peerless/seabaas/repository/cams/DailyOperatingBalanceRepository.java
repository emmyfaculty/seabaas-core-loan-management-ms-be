package co.peerless.seabaas.repository.cams;

import co.peerless.seabaas.model.cams.DailyOperatingBalances;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DailyOperatingBalanceRepository extends JpaRepository<DailyOperatingBalances, Long> {

    List<DailyOperatingBalances> findAllByAccountNo(String accountNo);

}
