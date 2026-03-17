package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.LoanInterestUploadModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LoanInterestUploadRepository extends JpaRepository<LoanInterestUploadModel, UUID> {
    List<LoanInterestUploadModel> findByBatchIdAndIsValidTrue(String uuid);
    Page<LoanInterestUploadModel> findByBatchId(String uuid, Pageable pageable);
}
