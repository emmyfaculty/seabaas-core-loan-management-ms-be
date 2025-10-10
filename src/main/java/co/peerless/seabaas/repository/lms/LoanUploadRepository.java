package co.peerless.seabaas.repository.lms;


import co.peerless.seabaas.model.lms.LoanUploadModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface LoanUploadRepository extends JpaRepository<LoanUploadModel, UUID> {
}