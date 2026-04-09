package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.model.lms.LoanInterestUploadModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LoanInterestUploadRepository extends JpaRepository<LoanInterestUploadModel, UUID>, JpaSpecificationExecutor<LoanInterestUploadModel> {
    List<LoanInterestUploadModel> findByBatchIdAndIsValidTrueAndIsDeletedFalse(String uuid);

    Page<LoanInterestUploadModel> findByBatchIdAndIsDeletedFalse(String batchId, Pageable pageable);

    Optional<LoanInterestUploadModel> findByRequestIdAndRequestStatusAndIsDeletedFalse(UUID requestId, LoanStatus requestStatus);

    Optional<LoanInterestUploadModel> findByRequestIdAndIsDeletedFalse(UUID requestId);

    List<LoanInterestUploadModel> findAllByBatchIdAndIsValidTrueAndIsDeletedFalseAndProcessedFalse(String batchId);

    Page<LoanInterestUploadModel> findAllByBatchIdAndRequestStatusAndProcessedTrueAndIsDeletedFalse(String batchId, LoanStatus requestStatus, Pageable pageable);

    long countByBatchIdAndProcessedTrueAndIsDeletedFalse(String batchId);

    List<LoanInterestUploadModel> findByRequestIdInAndIsDeletedFalse(List<UUID> requestIds);
}
