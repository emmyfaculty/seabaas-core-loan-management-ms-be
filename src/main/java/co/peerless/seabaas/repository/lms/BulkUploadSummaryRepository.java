package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.BulkUploadSummaryModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BulkUploadSummaryRepository extends JpaRepository<BulkUploadSummaryModel, UUID>, JpaSpecificationExecutor<BulkUploadSummaryModel> {

    Optional<BulkUploadSummaryModel> findByBatchId(String batchId);

    Optional<BulkUploadSummaryModel> findByBatchIdAndStatus(String batchId, String status);

    Page<BulkUploadSummaryModel> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(String status);

    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM BulkUploadSummaryModel b WHERE b.status = :status")
    BigDecimal sumTotalAmountByStatus(String status);

    @Query("SELECT COALESCE(SUM(b.totalCount), 0) FROM BulkUploadSummaryModel b")
    Long sumTotalCount();

    @Query("SELECT COALESCE(SUM(b.successfulCount), 0) FROM BulkUploadSummaryModel b")
    Long sumSuccessfulCount();

    @Query("SELECT COALESCE(SUM(b.failedCount), 0) FROM BulkUploadSummaryModel b")
    Long sumFailedCount();
}
