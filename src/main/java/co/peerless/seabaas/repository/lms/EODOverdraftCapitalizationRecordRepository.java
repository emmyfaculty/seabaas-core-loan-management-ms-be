package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.EODOverdraftCapitalizationRecordModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EODOverdraftCapitalizationRecordRepository extends JpaRepository<EODOverdraftCapitalizationRecordModel, UUID> {
    @Query("from EODOverdraftCapitalizationRecordModel WHERE overdraftContractId = :overdraftContractId  AND status = 'Successful' ORDER BY capitalizationDate DESC LIMIT 1")
    List<EODOverdraftCapitalizationRecordModel> findLastSuccessfulEODCapitalization(UUID overdraftContractId);
}
