package com.bazaratech.seabaas.model;

import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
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
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "temp_loan_repayment_schedule")
@Getter
@Setter
public class TempLoanRepaymentScheduleModel implements Serializable {
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic(optional = false)
    @Column(name = "due_date")
    private LocalDateTime dueDate;

    @Basic(optional = true)
    @Column(name = "grace_period")
    private LocalDateTime gracePeriod;


    @Basic(optional = false)
    @Column(name = "total_amount")
    private Double totalAmount;

    @Basic(optional = false)
    @Column(name = "principal")
    private Double principal;

    @Basic(optional = false)
    @Column(name = "interest")
    private Double interest;

    @Column(name = "fees")
    private Double fees;

    @Column(name = "penalty")
    private Double penalty;

    @Column(name = "total_amount_paid")
    private Double totalAmountPaid;

    @Column(name = "principal_paid")
    private Double principalPaid;

    @Column(name = "interest_accrued")
    private Double interestAccrued;

    @Column(name = "fees_accrued")
    private Double feesAccrued;

    @Column(name = "penalty_accrued")
    private Double penaltyAccrued;

    @Column(name = "interest_paid")
    private Double interestPaid;

    @Column(name = "fees_paid")
    private Double feesPaid;

    @Column(name = "taxes")
    private Double taxes;

    @Column(name = "taxes_paid")
    private Double taxesPaid;

    @Column(name = "penalty_paid")
    private Double penaltyPaid;

    @Basic(optional = false)
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")
    private LoanRepaymentStatus paymentStatus;

    @Column(name = "deleted_date")
    private LocalDateTime deletedDate;

    @Lob
    @Column(name = "deleted_by_id")
    private UUID deletedById;

    @Column(name = "delete_by")
    private String deleteBy;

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
    private LocalDateTime dateCreated;

    @Lob
    @Column(name = "last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "last_modified_by")
    private String lastModifiedBy;

    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;

    //@Basic(optional = false)
    @Column(name = "tenant_id")
    private String tenantId;

    @Column(name = "loan_id")
    private UUID loanId;

    @Transient
    private String currency;

}
