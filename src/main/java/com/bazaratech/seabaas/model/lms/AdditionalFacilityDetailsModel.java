package com.bazaratech.seabaas.model.lms;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.util.UUID;

@Entity
@Table(name = "lm_additional_facility_details")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdditionalFacilityDetailsModel {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID facilityId;
    @Column(name = "lm_relationship_type")
    private String relationshipType;
    @Column(name = "lm_legal_status")
    private String legalStatus;
    @Column(name = "lm_sub_sector")
    private String subSector;
    @Column(name = "lm_business_lines")
    private String businessLines;
    @Column(name = "lm_request_id")
    private UUID requestId;
    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_unique_identifier_id")
    private UUID uniqueIdentifierId;
}
