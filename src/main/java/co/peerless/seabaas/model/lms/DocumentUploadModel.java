package co.peerless.seabaas.model.lms;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

/**
 * Entity for storing document upload responses from the document management service.
 */
@Data
@Entity
@Table(name = "lm_document_upload")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentUploadModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_document_id")
    private String documentId;

    @Column(name = "lm_key")
    private String key;

    @Column(name = "lm_file_name")
    private String fileName;

    @Column(name = "lm_original_filename")
    private String originalFilename;

    @Column(name = "lm_document_type")
    private String documentType;

    @Column(name = "lm_upload_type")
    private String uploadType;

    @Column(name = "lm_provider_id")
    private String providerId;

    @Column(name = "lm_provider_name")
    private String providerName;

    @Column(name = "lm_service_name")
    private String serviceName;

    @Column(name = "lm_url", length = 2000)
    private String url;

    @Column(name = "lm_blob_string", columnDefinition = "TEXT")
    private String blobString;

    @Column(name = "lm_success")
    private Boolean success;

    @Column(name = "lm_message")
    private String message;

    @Column(name = "lm_tenant_id")
    private String tenantId;

    @Column(name = "lm_created_by")
    private String createdBy;

    @Column(name = "lm_created_by_id")
    private UUID createdById;

    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;
}
