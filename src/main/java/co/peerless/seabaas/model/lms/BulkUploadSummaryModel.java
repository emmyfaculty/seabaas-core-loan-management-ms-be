package co.peerless.seabaas.model.lms;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

/**
 * Entity for bulk upload summary records.
 * Stores summary information for each bulk loan upload batch.
 */
@Entity
@Table(name = "lm_loan_bulk_upload_summary")
@Data
public class BulkUploadSummaryModel {

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_batch_id", nullable = false, unique = true)
    private String batchId;

    @Column(name = "lm_total_count")
    private Integer totalCount;

    @Column(name = "lm_successful_count")
    private Integer successfulCount;

    @Column(name = "lm_failed_count")
    private Integer failedCount;

    @Column(name = "lm_total_amount")
    private BigDecimal totalAmount;

    @Column(name = "lm_status")
    private String status;

    @Column(name = "lm_loan_type")
    private String loanType;

    @Column(name = "lm_file_name")
    private String fileName;

    @Column(name = "lm_file_id")
    private String fileId;

    @Column(name = "lm_file_url")
    private String fileUrl;

    @Column(name = "lm_upload_file_name")
    private String uploadFileName;

    @Column(name = "lm_created_by")
    private String createdBy;

    @Column(name = "lm_date_created_at")
    private Timestamp createdAt;

    @Column(name = "lm_date_updated_at")
    private Timestamp updatedAt;
}
