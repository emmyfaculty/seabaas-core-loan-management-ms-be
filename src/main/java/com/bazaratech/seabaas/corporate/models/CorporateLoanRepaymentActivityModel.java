/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.bazaratech.seabaas.corporate.models;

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
@Table(name = "loan_repayment_activity")
@Getter
@Setter
public class CorporateLoanRepaymentActivityModel implements Serializable {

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
    @Basic(optional = false)
    @Column(name = "action")
    private String action;
    @Lob
    @Column(name = "created_by_id")
    private String createdById;
    @Column(name = "created_by")
    private String createdBy;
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
    @Column(name = "emi")
    private BigInteger emi;
    @Basic(optional = false)
    @Column(name = "is_principal_repayment_successful")
    private boolean isPrincipalRepaymentSuccessful;
    @Column(name = "interest")
    private BigInteger interest;
    @Column(name = "outstanding_principal_at_the_beginning")
    private BigInteger outstandingPrincipalAtTheBeginning;
    @Column(name = "outstanding_principal_at_the_end")
    private BigInteger outstandingPrincipalAtTheEnd;
    @Column(name = "principal_component")
    private BigInteger principalComponent;
    @Basic(optional = false)
    @Column(name = "isPayment_calculation_completed")
    private boolean isPaymentcalculationcompleted;
    @Column(name = "interest_reference_id")
    private String interestReferenceId;
    @Basic(optional = false)
    @Column(name = "is_interest_repayment_successful")
    private boolean isInterestRepaymentSuccessful;
    @Column(name = "is_penalty_repayment_successful")
    private Boolean isPenaltyRepaymentSuccessful;
    @Column(name = "penalty_reference_id")
    private String penaltyReferenceId;
    @Column(name = "principal_reference_id")
    private String principalReferenceId;
    @Column(name = "penalty_amount_paid")
    private BigInteger penaltyAmountPaid;

    @JsonBackReference
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private CorporateLoanModel loanId;
}
