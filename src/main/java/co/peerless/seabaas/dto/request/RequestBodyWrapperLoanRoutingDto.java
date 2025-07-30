package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.LoanActivityState;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestBodyWrapperLoanRoutingDto {
    //private PermissionDto permission;
    String routingComment;
    LoanActivityState approvalCode;
}
