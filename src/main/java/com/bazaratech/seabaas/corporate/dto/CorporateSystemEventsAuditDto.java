package com.bazaratech.seabaas.corporate.dto;

import com.bazaratech.seabaas.model.LoanModel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Getter
@Setter
public class CorporateSystemEventsAuditDto {
    private UUID id;
    private String eventType;
    private UUID eventDescription;
    private UUID actorId;
    private String actorUsername;
    private UUID details;
    private String accessIpAddress;
    private String accessLocation;
    private String createdBy;
    private LocalDateTime dateCreated;

    private UUID lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private LoanModel loanId;

}
