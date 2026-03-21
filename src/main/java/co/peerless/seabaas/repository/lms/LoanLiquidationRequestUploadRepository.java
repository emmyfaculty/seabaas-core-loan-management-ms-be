package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.enums.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanLiquidationRequestUploadRepository extends JpaRepository<LoanLiquidationRequestUploadModel, UUID> {
    List<LoanLiquidationRequestUploadModel> findByBatchId(String batchId);
    List<LoanLiquidationRequestUploadModel> findByBatchIdAndStatus(String batchId, LoanStatus status);
}
