package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.dto.TransactionResponseDto;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.TranchMethodEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.Transient;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DisbursementTrancheResponseDto {

    private BigDecimal totalTranchAllocations;
    private BigDecimal outstandingUnallocatedAmt;
    private List<DisbursementTranch> tranches;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class DisbursementTranch {
        private UUID id;
        private Integer tranchId;
        private BigDecimal percentage;
        private BigDecimal amount;
        private LocalDateTime scheduledDisbursementDate;
        private String createdBy;
        private UUID createdById;
        private LocalDateTime dateCreated;
        private LocalDateTime disbursedDate;
        private DisbursementStatusEnum disbursementStatus;
        private LoanStatus tranchStatus;
        private DisbursementMethodEnum disburseMethod;
        private TranchMethodEnum applicableTranchMethod;
        private LoanRepaymentFrequency tranchFrequency;
        private Integer tranchTenorValue;
        private LoanTenorPeriod tranchTenorPeriod;
        private Integer customTranchIntervalValue;
        private LoanCustomTenorPeriod customTranchIntervalPeriod;
        private String reviewedBy;
        private String reviewerComment;
        private String reviewedBranch;
        private UUID reviewedById;
        private Timestamp reviewedDate;
        private UUID lastModifiedById;
        private String lastModifiedBy;
        private LocalDateTime lastModifiedDate;
        private LocalDateTime deletedDate;
        private UUID deletedById;
        private String deleteBy;
        //private String journal_request_body;

        private String journal_response_body;

        private TransactionResponseDto journalResponse;

        public TransactionResponseDto getJournalResponse() {
            if (journal_response_body != null) {
                ObjectMapper mapper = new ObjectMapper();
                try {
                    return mapper.readValue(journal_response_body, TransactionResponseDto.class);
                } catch (JsonProcessingException e) {
                    throw new RuntimeException("Failed to parse journal_response_body", e);
                }
            }
            return null;
        }
        //private String transactionReversalBody;
        private boolean isTransactionReversed;
        private boolean isDisbursed;
        private UUID requestId;
        private UUID loanId;
    }

}
