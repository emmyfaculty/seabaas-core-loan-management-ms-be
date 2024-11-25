package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

import com.bazaratech.seabaas.model.lms.LoanModel;

/**
 *
 * @author sakawabob
 */
@Getter
@Setter
public class SystemEventsAuditDto {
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
