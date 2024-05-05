package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

import com.bazaratech.seabaas.enums.LoanActivityState;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "loan_activity")
@Getter
@Setter
public class LoanActivityModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Column(name = "comment_text")
    private String commentText;
    @Enumerated(EnumType.STRING)
    @Column(name = "action")
    private LoanActivityState action;
    @Basic(optional = false)
    @Lob
    @Column(name = "created_by_id")
    private UUID createdById;
    @Basic(optional = false)
    @Column(name = "created_by")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;
    @Lob
    @Column(name = "last_modified_by_id")
    private UUID lastModifiedById;
    @Column(name = "last_modified_by")
    private String lastModifiedBy;
    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;
    @Column(name = "tenant_id")
    private String tenantId;
    @Column(name = "loan_id")
    private UUID loanId;
    @Column(name = "next_action")
    private String nextAction;

}
