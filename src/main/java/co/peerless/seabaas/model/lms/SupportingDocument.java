package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.DocumentStatus;
import co.peerless.seabaas.enums.LoanRequestType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_supporting_documents")
@Getter
@Setter
public class SupportingDocument {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_loan_id", nullable = false)
    private UUID loanId;

    @Column(name = "lm_request_id", nullable = true)
    private UUID requestId;

    @Column(name = "lm_url")
    private String url;

    @Column(name = "lm_file_name", length = 455)
    private String fileName;

    @Column(name = "lm_document_reference_id")
    private UUID documentReferenceId;

    @Column(name = "lm_status", length = 50)
    @Enumerated(value = EnumType.STRING)
    private DocumentStatus status;

    @Column(name = "lm_created_at")
    private LocalDateTime createdAt;

    @Column(name = "lm_created_by", length = 255)
    private String createdBy;

    @Column(name = "lm_created_by_id", nullable = false)
    private UUID createdById;

    @Column(name = "lm_updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "lm_updated_by", length = 255)
    private String updatedBy;

    @Column(name = "lm_updated_by_id")
    private UUID updatedById;

    @Column(name = "lm_request_type", length = 50)
    @Enumerated(value = EnumType.STRING)
    private LoanRequestType requestType;
}
