package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.DocumentStatus;
import com.bazaratech.seabaas.model.lms.SupportingDocument;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SupportingDocumentRepository extends JpaRepository<SupportingDocument, UUID> {

    List<SupportingDocument> findByRequestIdAndStatus(UUID requestId, DocumentStatus status);
    List<SupportingDocument> findByRequestId(UUID requestId);
}
