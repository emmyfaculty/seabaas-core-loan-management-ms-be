package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "interest_accrual_activity")
@Getter
@Setter
public class InterestAccrualActivityModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Column(name = "interest_accrual")
    private BigInteger interestAccrual;
    @Column(name = "is_interest_accrual_repayment_successful")
    private Boolean isInterestAccrualRepaymentSuccessful;
    @Column(name = "interest_accrual_reference_id")
    private String interestAccrualReferenceId;
    @Column(name = "action")
    private String action;
    @Column(name = "comment")
    private String comment;
    @Basic(optional = false)
    @Lob
    @Column(name = "created_by_id")
    private String createdById;
    @Column(name = "created_by")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;
    @Lob
    @Column(name = "last_modified_by_id")
    private String lastModifiedById;
    @Column(name = "last_modified_by")
    private String lastModifiedBy;
    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;
    @Column(name = "tenant_id")
    private String tenantId;
    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;
    @Lob
    @Column(name = "deleted_by_id")
    private String deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
    @Column(name = "request")
    private String request;
    @Column(name = "response")
    private String response;

    @JsonBackReference
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private LoanModel loanId;
}
