package co.peerless.seabaas.model.lms;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_journal_posting_model")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class JournalPostingModel implements Serializable {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic(optional = true)
    @Column(name = "lm_request_id")
    private String requestId;

    @Basic(optional = true)
    @Column(name = "lm_transaction_id")
    private String transactionId;

    @Basic(optional = true)
    @Column(name = "lm_transaction_type")
    private String transactionType;

    @Basic(optional = true)
    @Column(name = "lm_initiatedby_branch_code")
    private String initiatedByBranchCode;

    @Basic(optional = true)
    @Column(name = "lm_approved_branchcode")
    private String approvedByBranchCode;

    @Column(name = "lm_debit_account_number")
    private String debitAccountNumber;

    @Column(name = "lm_debit_narration")
    private String debitNarration;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_loan_account")
    private String loanAccount;

    @Column(name = "lm_debit_amount")
    private BigDecimal debitAmount;

    @Column(name = "lm_credit_account_number")
    private String creditAccountNumber;

    @Column(name = "lm_credit_narration")
    private String creditNarration;

    @Column(name = "lm_currency")
    private String currency;

    @Column(name = "lm_credit_amount")
    private BigDecimal creditAmount;

    @Column(name = "lm_credit_loan_contract_id")
    private String loanContractId;

    @Column(name = "lm_response_message", columnDefinition = "text")
    private String responseMessage;

    @Column(name = "lm_response_code")
    private String responseCode;

    @Column(name = "lm_request_description", columnDefinition = "text")
    private String requestDescription;

    @Column(name = "lm_payment_status")
    private String paymentStatus;

    @Column(name = "lm_cob_date")
    private String lmCobDate;

    @Column(name = "lm_is_deleted")
    private Boolean isDeleted = false;

    @Basic(optional = false)
    @Column(name = "lm_initiated_date")
    private String initiatedDate;

    @Column(name = "lm_value_date")
    private String valueDate;

    @Column(name = "lm_created_at")
    private LocalDateTime createdAt;

    @Column(name = "lm_updated_at")
    private LocalDateTime updatedAt;

}


