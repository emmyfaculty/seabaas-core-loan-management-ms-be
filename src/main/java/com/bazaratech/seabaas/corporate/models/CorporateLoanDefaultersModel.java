package com.bazaratech.seabaas.corporate.models;

import com.bazaratech.seabaas.model.LoanModel;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.OneToOne;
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
@Table(name = "loan_defaulters")
@Getter
@Setter
public class CorporateLoanDefaultersModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Basic(optional = false)
    @Column(name = "no_of_day_defaulted")
    private int noOfDayDefaulted;
    @Basic(optional = false)
    @Lob
    @Column(name = "created_dy_id")
    private String createdDyId;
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
    @Column(name = "approved_by")
    private String approvedBy;
    @Lob
    @Column(name = "approved_by_id")
    private String approvedById;
    @Column(name = "approved_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime approvedDate;
    @Column(name = "penalty_charges")
    private BigInteger penaltyCharges;
    @Column(name = "tenant_id")
    private String tenantId;
    @Basic(optional = false)
    @Column(name = "defaulted_interest_amount")
    private BigInteger defaultedInterestAmount;
    @Basic(optional = false)
    @Column(name = "defaulted_principal_amount")
    private BigInteger defaultedPrincipalAmount;
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @OneToOne(optional = false)
    private CorporateLoanModel loanId;
}
