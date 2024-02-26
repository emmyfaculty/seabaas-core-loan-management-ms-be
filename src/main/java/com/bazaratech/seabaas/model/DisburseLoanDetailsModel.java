package com.bazaratech.seabaas.model;

import java.io.Serializable;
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
@Table(name = "disburseloandetails")
@Getter
@Setter
public class DisburseLoanDetailsModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private String id;
    @Lob
    @Column(name = "JournalPostingRequest")
    private String journalPostingRequest;
    @Basic(optional = false)
    @Column(name = "DisbursementMethod")
    private String disbursementMethod;
    @Lob
    @Column(name = "JourrnalPostingResponse")
    private String jourrnalPostingResponse;
    @Column(name = "DisburseDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date disburseDate;
    @Basic(optional = false)
    @Lob
    @Column(name = "CreatedById")
    private String createdById;
    @Basic(optional = false)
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
    @Column(name = "ApprovedBy")
    private String approvedBy;
    @Lob
    @Column(name = "ApprovedById")
    private String approvedById;
    @Column(name = "ApprovedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date approvedDate;
    @Basic(optional = false)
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
    @JoinColumn(name = "LoanId", referencedColumnName = "Id")
    @ManyToOne(optional = false)
    private LoanModel loanId;
}
