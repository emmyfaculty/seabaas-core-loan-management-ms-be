package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.enums.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanLiquidationRequestUploadRepository extends JpaRepository<LoanLiquidationRequestUploadModel, UUID>,
        JpaSpecificationExecutor<LoanLiquidationRequestUploadModel> {
    List<LoanLiquidationRequestUploadModel> findByBatchId(String batchId);
    List<LoanLiquidationRequestUploadModel> findByBatchIdAndIsDeleted(String batchId, Boolean isDeleted);
    List<LoanLiquidationRequestUploadModel> findByBatchIdAndStatus(String batchId, LoanStatus status);
    long countByBatchIdAndStatus(String batchId, LoanStatus status);
}
