package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BulkLoanRequestRepository extends JpaRepository<BulkLoanRequestModel, UUID>, JpaSpecificationExecutor<BulkLoanRequestModel> {

    List<BulkLoanRequestModel> findByBatchId(String batchId);

    List<BulkLoanRequestModel> findByBatchIdAndValidationStatus(String batchId, String validationStatus);

    List<BulkLoanRequestModel> findByBatchIdAndStatus(String batchId, LoanStatus status);

    Page<BulkLoanRequestModel> findAllByOrderByDateCreatedDesc(Pageable pageable);

    Page<BulkLoanRequestModel> findByBatchIdOrderByDateCreatedDesc(String batchId, Pageable pageable);

    Page<BulkLoanRequestModel> findByStatusOrderByDateCreatedDesc(LoanStatus status, Pageable pageable);

    Page<BulkLoanRequestModel> findByValidationStatusOrderByDateCreatedDesc(String validationStatus, Pageable pageable);
}
