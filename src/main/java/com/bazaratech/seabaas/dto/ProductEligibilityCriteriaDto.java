package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.Collection;

@Getter
@Setter
public class ProductEligibilityCriteriaDto implements Serializable {
    private UUID id;
    private String status;
    private String earnType;
    private BigDecimal earnValue;
    private int earnPeriodValue;
    private String earnPeriod;
    private boolean requireEarning;
    private boolean requireEquityContrib;
    private String equityContribType;
    private BigDecimal contributionValueFrom;
    private BigDecimal contributionValueTo;
    private boolean requireSecurity;
    private boolean requireOtherEligibilityCriteria;
    private boolean hasEligibility;
    private boolean isDraft;
    private LocalDateTime deletedDate;
    private String deletedById;
    private String deleteBy;
    private String approvedBy;
    private String approvedById;
    private LocalDateTime approvedDate;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private String tenantId;

    private Collection<EligibilityCriteriaSecurityDocDto> eligibilityCriteriaSecurityDocCollection;
    private ProductDto productId;

}
