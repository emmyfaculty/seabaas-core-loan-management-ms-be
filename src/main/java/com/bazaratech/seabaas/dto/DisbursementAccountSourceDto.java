package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class DisbursementAccountSourceDto {
    private UUID id;
    private String accountSource;
    private String createdBy;
    private LocalDateTime dateCreated;
    private UUID lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
}

