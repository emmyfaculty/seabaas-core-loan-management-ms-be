package com.bazaratech.seabaas.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
public class ChargeAndTaxDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String disbursementTranchId;
    private String chargeType;
    private Double charge;
    private String unit;
    private String chargeAmountType;
    private String percentCharge;
    private String name;
    private String description;
    private String ledger;
    private UUID createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private UUID lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String approvedBy;
    private boolean isJournalPosted;
    private boolean transactionReversed;
    private String transactionResponseBody;
    private String chargeTaxRequestJson;
    private String chargeTaxResponseJson;
}

