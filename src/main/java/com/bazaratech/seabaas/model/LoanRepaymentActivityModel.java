/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigInteger;
import java.util.Date;

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "loanrepaymentactivity")
@Getter
@Setter
public class LoanRepaymentActivityModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private String id;
    @Basic(optional = false)
    @Column(name = "Comment")
    private String comment;
    @Basic(optional = false)
    @Column(name = "Action")
    private String action;
    @Lob
    @Column(name = "CreatedById")
    private String createdById;
    @Column(name = "CreatedBy")
    private String createdBy;
    @Column(name = "DateCreated")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dateCreated;
    @Lob
    @Column(name = "LastModifiedById")
    private String lastModifiedById;
    @Column(name = "LastModifiedBy")
    private String lastModifiedBy;
    @Column(name = "LastModifiedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lastModifiedDate;
    @Column(name = "TenantId")
    private String tenantId;
    @Column(name = "DeletedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date deletedDate;
    @Lob
    @Column(name = "DeletedById")
    private String deletedById;
    @Column(name = "DeleteBy")
    private String deleteBy;
    @Column(name = "EMI")
    private BigInteger emi;
    @Basic(optional = false)
    @Column(name = "IsPrincipalRepaymentSuccessful")
    private boolean isPrincipalRepaymentSuccessful;
    @Column(name = "Interest")
    private BigInteger interest;
    @Column(name = "OutstandingPrincipalAtTheBeginning")
    private BigInteger outstandingPrincipalAtTheBeginning;
    @Column(name = "OutstandingPrincipalAtTheEnd")
    private BigInteger outstandingPrincipalAtTheEnd;
    @Column(name = "PrincipalComponent")
    private BigInteger principalComponent;
    @Basic(optional = false)
    @Column(name = "IsPaymentCalculationCompleted")
    private boolean isPaymentCalculationCompleted;
    @Column(name = "InterestReferenceId")
    private String interestReferenceId;
    @Basic(optional = false)
    @Column(name = "IsInterestRepaymentSuccessful")
    private boolean isInterestRepaymentSuccessful;
    @Column(name = "IsPenaltyRepaymentSuccessful")
    private Boolean isPenaltyRepaymentSuccessful;
    @Column(name = "PenaltyReferenceId")
    private String penaltyReferenceId;
    @Column(name = "PrincipalReferenceId")
    private String principalReferenceId;
    @Column(name = "PenaltyAmountPaid")
    private BigInteger penaltyAmountPaid;
    @JoinColumn(name = "LoanId", referencedColumnName = "Id")
    @ManyToOne(optional = false)
    private LoanModel loanId;
}
