package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanRoutingDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestBodyWrapperLoanRoutingDto {
    private PermissionDto permission;
    LoanRoutingDto routingDetails;
    LoanActivityState approvalCode;
}
