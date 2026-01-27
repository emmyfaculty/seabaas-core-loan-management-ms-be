package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.DocumentUploadModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DocumentUploadRepository extends JpaRepository<DocumentUploadModel, UUID>, JpaSpecificationExecutor<DocumentUploadModel> {

    Optional<DocumentUploadModel> findByDocumentId(String documentId);

    List<DocumentUploadModel> findByServiceName(String serviceName);

    List<DocumentUploadModel> findByDocumentType(String documentType);

    List<DocumentUploadModel> findByUploadType(String uploadType);

    Optional<DocumentUploadModel> findFirstByUploadTypeOrderByDateCreatedDesc(String uploadType);

    List<DocumentUploadModel> findByCreatedById(UUID createdById);
}
