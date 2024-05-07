/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.bazaratech.seabaas.corporate.models;

import com.bazaratech.seabaas.model.LoanModel;
import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "corporate_loan_reconciliation_activity")
@Getter
@Setter
public class CorporateLoanReconciliationActivityModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Basic(optional = false)
    @Column(name = "comment")
    private String comment;
    @Column(name = "journal_entry_response_for_principal")
    private String journalEntryResponseForPrincipal;
    @Column(name = "journal_entry_response_for_interest")
    private String journalEntryResponseForInterest;
    @Column(name = "journal_entry_response_for_penalty")
    private String journalEntryResponseForPenalty;
    @Basic(optional = false)
    @Column(name = "loan_repayment_json_response")
    private String loanRepaymentJsonResponse;
    @Basic(optional = false)
    @Column(name = "is_principal_reconciled")
    private boolean isPrincipalReconciled;
    @Basic(optional = false)
    @Column(name = "is_interest_reconciled")
    private boolean isInterestReconciled;
    @Basic(optional = false)
    @Column(name = "is_penalty_reconciled")
    private boolean isPenaltyReconciled;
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
    @Column(name = "deleted_sate")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedSate;
    @Lob
    @Column(name = "deleted_by_id")
    private String deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
    @Column(name = "interest_amount_salculated")
    private BigInteger interestAmountSalculated;
    @Column(name = "interest_amount_credited")
    private BigInteger interestAmountCredited;
    @Column(name = "interest_amount_debited")
    private BigInteger interestAmountDebited;
    @Column(name = "penalty_amount_calculated")
    private BigInteger penaltyAmountCalculated;
    @Column(name = "penalty_amount_credited")
    private BigInteger penaltyAmountCredited;
    @Column(name = "penalty_amount_debited")
    private BigInteger penaltyAmountDebited;
    @Column(name = "principal_amount_calculated")
    private BigInteger principalAmountCalculated;
    @Column(name = "principal_amount_credited")
    private BigInteger principalAmountCredited;
    @Column(name = "principal_amount_debited")
    private BigInteger principalAmountDebited;
    @Basic(optional = false)
    @Column(name = "interest_accrual_calculated")
    private BigInteger interestAccrualCalculated;
    @Basic(optional = false)
    @Column(name = "interest_accrual_credited")
    private BigInteger interestAccrualCredited;
    @Basic(optional = false)
    @Column(name = "interest_accrual_debited")
    private BigInteger interestAccrualDebited;
    @Basic(optional = false)
    @Column(name = "is_interest_accrual_reconciled")
    private boolean isInterestAccrualReconciled;
    @Column(name = "journal_entry_response_for_interest_accrual")
    private String journalEntryResponseForInterestAccrual;

    @JsonBackReference
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private CorporateLoanModel loanId;

}
