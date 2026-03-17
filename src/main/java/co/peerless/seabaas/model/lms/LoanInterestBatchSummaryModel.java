package co.peerless.seabaas.model.lms;

import jakarta.persistence.*;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

@Data
@Entity
@Table(name = "lm_loan_interest_batch_upload_summary")
@Setter
@Getter
public class LoanInterestBatchSummaryModel implements Serializable {
    private static final long serialVersionUID = 1L;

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

    @Column(name = "lm_valid_count")
    private Integer validCount;

    @Column(name = "lm_invalid_count")
    private Integer invalidCount;

    @Column(name = "lm_status")
    private String status;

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
}
