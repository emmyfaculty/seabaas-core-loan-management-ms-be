package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanDraftDto;
import com.bazaratech.seabaas.dto.LoanDto;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class RequestBodyWrapperDraftDto {
    private PermissionDto permission;
    private LoanDraftDto loan;
    private List<UUID> collateral;
}
