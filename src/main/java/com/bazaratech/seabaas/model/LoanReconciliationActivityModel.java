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
@Table(name = "loanreconciliationactivity")
@Getter
@Setter
public class LoanReconciliationActivityModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private String id;
    @Basic(optional = false)
    @Column(name = "Comment")
    private String comment;
    @Column(name = "JournalEntryResponseForPrincipal")
    private String journalEntryResponseForPrincipal;
    @Column(name = "JournalEntryResponseForInterest")
    private String journalEntryResponseForInterest;
    @Column(name = "JournalEntryResponseForPenalty")
    private String journalEntryResponseForPenalty;
    @Basic(optional = false)
    @Column(name = "LoanRepaymentJsonResponse")
    private String loanRepaymentJsonResponse;
    @Basic(optional = false)
    @Column(name = "IsPrincipalReconciled")
    private boolean isPrincipalReconciled;
    @Basic(optional = false)
    @Column(name = "IsInterestReconciled")
    private boolean isInterestReconciled;
    @Basic(optional = false)
    @Column(name = "IsPenaltyReconciled")
    private boolean isPenaltyReconciled;
    @Basic(optional = false)
    @Lob
    @Column(name = "CreatedById")
    private String createdById;
    @Column(name = "CreatedBy")
    private String createdBy;
    @Basic(optional = false)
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
    @Column(name = "InterestAmountCalculated")
    private BigInteger interestAmountCalculated;
    @Column(name = "InterestAmountCredited")
    private BigInteger interestAmountCredited;
    @Column(name = "InterestAmountDebited")
    private BigInteger interestAmountDebited;
    @Column(name = "PenaltyAmountCalculated")
    private BigInteger penaltyAmountCalculated;
    @Column(name = "PenaltyAmountCredited")
    private BigInteger penaltyAmountCredited;
    @Column(name = "PenaltyAmountDebited")
    private BigInteger penaltyAmountDebited;
    @Column(name = "PrincipalAmountCalculated")
    private BigInteger principalAmountCalculated;
    @Column(name = "PrincipalAmountCredited")
    private BigInteger principalAmountCredited;
    @Column(name = "PrincipalAmountDebited")
    private BigInteger principalAmountDebited;
    @Basic(optional = false)
    @Column(name = "InterestAccrualCalculated")
    private BigInteger interestAccrualCalculated;
    @Basic(optional = false)
    @Column(name = "InterestAccrualCredited")
    private BigInteger interestAccrualCredited;
    @Basic(optional = false)
    @Column(name = "InterestAccrualDebited")
    private BigInteger interestAccrualDebited;
    @Basic(optional = false)
    @Column(name = "IsInterestAccrualReconciled")
    private boolean isInterestAccrualReconciled;
    @Column(name = "JournalEntryResponseForInterestAccrual")
    private String journalEntryResponseForInterestAccrual;
    @JoinColumn(name = "LoanId", referencedColumnName = "Id")
    @ManyToOne(optional = false)
    private LoanModel loanId;

}
