package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.OverdraftTransactionModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;


@Repository
public interface OverdraftTransactionRepository extends JpaRepository<OverdraftTransactionModel, UUID> {

        List<OverdraftTransactionModel> findByOverdraftSessionId(UUID overdraftSessionId);  

        @Query("from OverdraftTransactionModel where overdraftContractId = ?1 and dateCreated <= ?2 and dateCreated > ?3 order by dateCreated desc")
        List<OverdraftTransactionModel> findByOverdraftContractId(UUID overdraftSessionId, LocalDateTime startDate, LocalDateTime endDate);  

}
