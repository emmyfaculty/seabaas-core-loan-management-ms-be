package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.BulkUploadSummaryModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface BulkUploadSummaryRepository extends JpaRepository<BulkUploadSummaryModel, UUID> {

    Optional<BulkUploadSummaryModel> findByBatchId(String batchId);
}
