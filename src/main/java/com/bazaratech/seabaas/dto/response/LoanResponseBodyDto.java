package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.dto.LoanRepaymentDto;
import com.bazaratech.seabaas.dto.SupportingDocumentDto;
import com.bazaratech.seabaas.dto.request.ChargeRequestDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanRequestType;
import com.bazaratech.seabaas.enums.PerfomanceConfigurationEnum;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.lms.AdditionalFacilityDetailsModel;
import com.bazaratech.seabaas.model.lms.LoanAssetModel;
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
