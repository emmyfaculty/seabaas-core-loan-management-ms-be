package co.peerless.seabaas.model.lms;


import co.peerless.seabaas.enums.BatchPostStatus;
import co.peerless.seabaas.enums.PostItem;
import co.peerless.seabaas.enums.PostProcess;
import co.peerless.seabaas.enums.WebHookStatus;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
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
@Table(name = "lm_journal_repayment_post")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class JournalPostRepayModel implements Serializable {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic(optional = true)
    @Column(name = "lm_run_id")
    private String lmRunId;

    @Basic(optional = true)
    @Column(name = "lm_schedule_id")
    private UUID scheduleId;

    @Basic(optional = true)
    @Column(name = "lm_batch_id")
    private String batchId;

    @Basic(optional = true)
    @Column(name = "lm_group_req_id")
    private String groupReqId;


    @Basic(optional = true)
    @Column(name = "lm_request_id")
    private String requestId;

    @Basic(optional = true)
    @Column(name = "lm_single_request_id")
    private String singleRequestId;

    @Basic(optional = true)
    @Column(name = "lm_post_item_type")
    @Enumerated(EnumType.STRING)
    private PostItem postItemType;// Interest or Principal or penalty

    @Basic(optional = true)
    @Column(name = "item_in_schedule")
    private String itemInSchedule;// In or Pr or pe

    @Basic(optional = true)
    @Column(name = "lm_repayment_type")
    private String repaymentType;

    @Basic(optional = true)
    @Column(name = "lien_request_id")
    private UUID lienRequestId;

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

    @Column(name = "lm_debit_amount")
    private BigDecimal debitAmount;

    @Column(name = "lm_owed_amount")
    private BigDecimal owedAmount;

    @Column(name = "lm_single_status_response_message", columnDefinition = "text")
    private String singleStatusResponseMessage;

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

    @Column(name = "lm_prv_item_amt")

    private BigDecimal lm_prvItemAmt;

    @Column(name = "lm_available_balance")
    private BigDecimal availableBalance;

    @Column(name = "lm_current_available_balance")
    private BigDecimal currentAvailableBalance;

    @Column(name = "lm_is_funds_swept")
    private boolean isFundsSwept;

    @Column(name = "lm_batch_post_status")
    @Enumerated(EnumType.STRING)
    private BatchPostStatus batchPostStatus;

    @Column(name = "lm_web_hook_status")
    @Enumerated(EnumType.STRING)
    private WebHookStatus webHookStatus;

    @Column(name = "lm_post_process")
    @Enumerated(EnumType.STRING)
    private PostProcess postProcess;

    @Column(name = "lm_response_message", columnDefinition = "text")
    private String responseMessage;

    @Column(name = "lm_status_response_message", columnDefinition = "text")
    private String statusResponseMessage;

    @Column(name = "lm_single_response_message", columnDefinition = "text")
    private String singleResponseMessage;

    @Column(name = "lm_response_code")
    private String responseCode;

    @Column(name = "lm_response_error_message")
    private String responseErrorMessage;

    @Column(name = "lm_response_description")
    private String responseDescription;

    @Column(name = "lm_post_count")
    private int postedCount;

    @Column(name = "lm_branch_code")
    private String branchCode;

    @Column(name = "lm_payment_status")
    private boolean paymentStatus;

    @Column(name = "lm_has_updated_schedule")
    private boolean hasUpdatedSchedule;

    @Column(name = "lm_is_last_batch_item")
    private boolean isLastBatchItem;

    @Column(name = "lm_cob_date")
    private String lmCobDate;

    @Basic(optional = false)
    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;

    @Column(name = "lm_posted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lmPostedDate;

    @Column(name = "lm_updated_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime updatedDate;

    @Column(name = "lm_posted_response_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lmPostedRespDate;

    @Column(name = "status_count")
    private int statusCount;

    @Column(name = "manual_update_reason", columnDefinition = "text")
    private String manualUpdateReason;

    @Column(name = "manual_update_by")
    private String manualUpdatedBy;

    @Column(name = "manual_update_time")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime manualUpdateTime;


}


