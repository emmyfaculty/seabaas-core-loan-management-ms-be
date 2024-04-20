package com.bazaratech.seabaas.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
public class EquityContributionsDto {
    private UUID id;
    private String createdBy;
    private LocalDateTime dateCreated;
    private UUID lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private LocalDateTime deletedDate;
    private UUID deletedById;
    private String deleteBy;
    private String journal_request_body;
    private String journal_response_body;
    private String transactionReversalBody;
    private boolean isTransactionReversed;
    private boolean isTransactionSuccess;
    private UUID loanId;
}
