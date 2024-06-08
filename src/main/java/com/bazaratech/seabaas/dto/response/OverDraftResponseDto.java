package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftSessionModel;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class OverDraftResponseDto {
    private OverdraftContractModel data;
    private OverdraftSessionModel activeSession;
  
}
