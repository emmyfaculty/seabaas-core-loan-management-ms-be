package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.dto.LoanRepaymentDto;
import co.peerless.seabaas.dto.SupportingDocumentDto;
import co.peerless.seabaas.dto.request.CustomRepaymentDateRange;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.MoratoriumTypeEnum;
import co.peerless.seabaas.enums.PerfomanceConfigurationEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.model.lms.AdditionalFacilityDetailsModel;
import co.peerless.seabaas.model.lms.LoanAssetModel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanResponseBodyDto {
    private UUID requestId;
    private UUID loanId;
    private String loanAccount;
    private LoanActivityState loanStatus;
    private String performanceCategoryName;
    private PerfomanceConfigurationEnum performanceCategoryGroup;
    private LoanResponseDto loan;
    private LoanRepaymentDto loanRepayments;
    private LoanRequestType loanRequestType;
    private String productName;
    private BigDecimal disburseAmount;
    private Boolean isMoratoriumReq;
    private MoratoriumTypeEnum moratoriumType;
    private Integer moratoriumValue;
    private String moratoriumPeriod;
    private MoratoriumDuration moratoriumDuration;
    private Timestamp updatedOn;
    private String reviewedBy;
    private UUID loanTypeId;
    private String loanTypeName;
    private Boolean isRecord;
    private Boolean isRequest;
    private Boolean isDraft;
    private RequestStatusEnum recordStatus;
    private String initiatedBy;
    private String updatedColumns;
    private Timestamp loanMaturityDate;
    private Timestamp createdOn;
    private Timestamp reviewedOn;
    private Timestamp bookedDate;
    private Timestamp disbursedDate;
    private List<ChargeResponseDto> charges;
    private List<LoanAssetModel> collaterals;
    private List<SupportingDocumentDto> supportingDocuments;
    private DisbursementTrancheResponseDto disbursementTranches;
    private AdditionalFacilityDetailsModel additionalFacilityDetails;
    private LoanContractResponseBodyWrapperDto loanContracts;

}
