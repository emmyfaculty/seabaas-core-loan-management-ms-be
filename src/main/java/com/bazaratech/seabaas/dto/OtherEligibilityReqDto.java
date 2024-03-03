package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;

@Getter
@Setter
public class OtherEligibilityReqDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String title;
    private String status;
    private String description;
    private String acceptedFormat;
    private boolean isDocRequired;
    private int periodValue;
    private String period;
    private String createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String approvedBy;
    private String approvedById;
    private LocalDateTime approvedDate;
    private String tenantId;
    private LocalDateTime deletedDate;
    private String deletedById;
    private String deleteBy;

    private Collection<EligibilityCriteriaSecurityDocDto> eligibilityCriteriaSecurityDocCollection;

}
