package com.bazaratech.seabaas.dto;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;

import lombok.Getter;
import lombok.Setter;

/**
 * DTO class for transferring Security Document data.
 *
 * Note: This class does not contain JPA annotations and database-related details.
 * It is meant to represent the data for transfer between layers.
 *
 * @author sakawabob
 */
@Getter
@Setter
public class SecurityDocumentDto {
    private UUID id;
    private String name;
    private String status;
    private String type;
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
