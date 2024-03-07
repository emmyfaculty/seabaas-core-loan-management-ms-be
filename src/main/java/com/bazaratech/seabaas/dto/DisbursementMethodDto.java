package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class DisbursementMethodDto {
    private UUID id;
    private String disbursementName;
    private String createdBy;
    private int isDisbursementDateRequired;
    private LocalDateTime dateCreated;
    private UUID lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
}

