package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.EODOverdraftRecordModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EODOverdraftRecordRepository extends JpaRepository<EODOverdraftRecordModel, UUID> {
    @Query("from EODOverdraftRecordModel WHERE overdraftContractId = :overdraftContractId  AND status = 'Successful' ORDER BY accrualDate DESC LIMIT 1")
    List<EODOverdraftRecordModel> findLastSuccessfulEODAccrual(UUID overdraftContractId);
}
