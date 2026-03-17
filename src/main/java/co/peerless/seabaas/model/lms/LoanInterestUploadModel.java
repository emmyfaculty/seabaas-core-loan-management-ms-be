package co.peerless.seabaas.model.lms;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.apache.poi.hssf.record.BookBoolRecord;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

@Data
@Entity
@Table(name = "lm_loan_interest_upload")
@Setter
@Getter
public class LoanInterestUploadModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID requestId;

    // Bulk upload tracking fields
    @Column(name = "lm_batch_id")
    private String batchId;

    @Column(name = "lm_acct_no")
    private String loanAccount;

    @Column(name = "lm_rate")
    private BigDecimal interestRate;

    @Column(name = "lm_is_valid")
    private boolean isValid = false;

    @Column(name = "lm_message")
    private String message;

    @Column(name = "lm_reason", length = 2000)
    private String reason;

    @Column(name = "lm_is_processed")
    private boolean processed = false;

    @JsonIgnore
    @Column(name = "lm_created_by")
    private String createdBy;

    @JsonIgnore
    @Lob
    @Column(name = "lm_created_by_id")
    private UUID createdById;

    @JsonIgnore
    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @JsonIgnore
    @Lob
    @Column(name = "lm_last_modified_by_id")
    private UUID lastModifiedById;

    @JsonIgnore
    @Column(name = "lm_last_modified_by")
    private String lastModifiedBy;

    @JsonIgnore
    @Column(name = "lm_last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;
}
