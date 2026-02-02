package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.BulkUploadSummaryModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface BulkUploadSummaryRepository extends JpaRepository<BulkUploadSummaryModel, UUID>, JpaSpecificationExecutor<BulkUploadSummaryModel> {

    Optional<BulkUploadSummaryModel> findByBatchId(String batchId);

    Optional<BulkUploadSummaryModel> findByBatchIdAndStatus(String batchId, String status);

    Page<BulkUploadSummaryModel> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
