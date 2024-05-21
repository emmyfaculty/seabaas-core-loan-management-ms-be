package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.sql.Timestamp;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanResponseBodyDto {
    private UUID loanId;
    private String loanAccount;
    private LoanActivityState loanStatus;
    private LoanResponseDto loan;
    private String productName;
    private Timestamp updatedOn;
    private String reviewedBy;
    private UUID loanTypeId;
    private LoanTypesEnum loanTypeName;
    private Boolean isRecord;
    private Boolean isRequest;
    private Boolean isDraft;
    private RequestStatusEnum recordStatus;
    private String createdBy;
    private String updatedColumns;
}
