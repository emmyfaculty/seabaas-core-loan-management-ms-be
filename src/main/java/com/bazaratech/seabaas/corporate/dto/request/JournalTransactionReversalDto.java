package com.bazaratech.seabaas.corporate.dto.request;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class JournalTransactionReversalDto {

    private String transactionId;
    private String modifiedBy;
}
