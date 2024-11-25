package com.bazaratech.seabaas.dto.response;

import java.util.List;

import com.bazaratech.seabaas.model.lms.OverdraftSessionModel;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class OverDraftResponseDto {
    private String status;
    private String message;
    private InnerOverDraftResponseDto overdraftData;
    private List<OverdraftSessionModel> overdraftSessions;
}



