package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.UUID;

import com.bazaratech.seabaas.enums.DisbursementAccountSourceEnum;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.InterestAccrualOptionEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;

import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.enums.TransactionType;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.Setter;
import lombok.Builder.Default;

import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Data
@Entity
@Table(name = "Loan")
@Setter
public class InterestTransactionModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @NotNull
    @Basic(optional = false)
    @Column(name = "loan_id")
    private UUID loanId;

    @NotNull
    @Basic(optional = false)
    @Column(name = "loan_repayment_schedule_id")
    private UUID loanRepaymentScheduleId;

    @NotNull
    @Basic(optional = false)
    @Enumerated(EnumType.STRING)
    @Column(name = "tranaction_type")
    private TransactionType transactionType;

    @Column(name = "value")
    private String value;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp createdAt;

    @NotNull
    @Basic(optional = false)
    @Column(name = "created_by")
    private boolean isLoanDraft;


}
