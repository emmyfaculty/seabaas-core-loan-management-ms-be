package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.DocumentStatus;
import co.peerless.seabaas.model.lms.SupportingDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SupportingDocumentRepository extends JpaRepository<SupportingDocument, UUID> {

    List<SupportingDocument> findByRequestIdAndStatus(UUID requestId, DocumentStatus status);
    List<SupportingDocument> findByRequestId(UUID requestId);
}
