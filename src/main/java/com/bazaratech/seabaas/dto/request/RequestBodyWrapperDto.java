package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanDto;
import jakarta.validation.Valid;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestBodyWrapperDto {
    private PermissionDto permission;
    //@Valid
    private LoanDto loan;
}
