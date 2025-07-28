package co.peerless.seabaas.model.lms;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "lm_loan_activity")
@Getter
@Setter
public class LoanActivityModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_comment_text")
    private String commentText;

    @Column(name = "lm_action")
    private String action;

    @Basic(optional = false)
    @Lob
    @Column(name = "lm_created_by_id")
    private UUID createdById;

    @Basic(optional = false)
    @Column(name = "lm_created_by")
    private String createdBy;

    @Basic(optional = false)
    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @Lob
    @Column(name = "lm_last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "lm_last_modified_by")
    private String lastModifiedBy;

    @Column(name = "lm_last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;

    @Column(name = "lm_tenant_id")
    private String tenantId;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_next_action")
    private String nextAction;
}
