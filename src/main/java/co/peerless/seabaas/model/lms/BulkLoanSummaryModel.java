package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LoanBookingType;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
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
@Table(name = "lm_bulk_loan_booking")
@Data
public class BulkLoanSummaryModel {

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

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_loan_booking_type")
    private LoanBookingType loanBookingType;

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

    @Lob
    @Column(name = "lm_created_by_id")
    private UUID createdById;

    @Column(name = "lm_date_created")
    private Timestamp dateCreated;

    @Column(name = "lm_date_updated")
    private Timestamp dateUpdated;

    @Lob
    @Column(name = "lm_last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "lm_last_modified_by")
    private String lastModifiedBy;

    @Column(name = "lm_last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;

    @Column(name = "lm_reviewed_by")
    private String reviewedBy;

    @Column(name = "lm_reviewer_branch")
    private String reviewerBranch;

    @Lob
    @Column(name = "lm_reviewed_by_id")
    private UUID reviewedById;

    @Column(name = "lm_reviewed_date")
    private Timestamp reviewedDate;

    @Column(name = "lm_is_deleted")
    private Boolean isDeleted = false;

    @Column(name = "lm_deleted_date")
    private Timestamp deletedDate;

    @Lob
    @Column(name = "lm_deleted_by_id")
    private UUID deletedById;

    @Column(name = "lm_deleted_by")
    private String deletedBy;
}
