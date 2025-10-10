package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.model.lms.AdditionalFacilityDetailsModel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class RestructuringLoanResponseDto {
    private UUID loanId;
    private BigDecimal totalOutstandingBalance;
    private String loanAccount;
    private LoanActivityState loanStatus;
    private String productName;
    private Timestamp updatedOn;
    private String reviewedBy;
    private UUID loanTypeId;
    private String loanTypeName;
    private Boolean isRecord;
    private Boolean isRequest;
    private Boolean isDraft;
    private RequestStatusEnum recordStatus;
    private String createdBy;
    private LoanResponseDto loan;
    private AdditionalFacilityDetailsModel additionalFacilityDetails;

}
