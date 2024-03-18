package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanDraftDto;
import com.bazaratech.seabaas.dto.LoanDto;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestBodyWrapperDraftDto {
    private PermissionDto permission;
    private LoanDraftDto loan;
}
