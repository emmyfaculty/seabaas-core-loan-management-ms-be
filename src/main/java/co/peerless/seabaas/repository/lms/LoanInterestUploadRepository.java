package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.LoanInterestUploadModel;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;

import java.awt.print.Pageable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LoanInterestUploadRepository extends JpaRepository<LoanInterestUploadModel, UUID> {
    List<LoanInterestUploadModel> findByBatchIdAndValidTrue(String uuid);
    Page<LoanInterestUploadModel> findByBatchId(String uuid, Pageable pageable);
}
