package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class EligibilityCriteriaSecurityDocDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private BigDecimal value;
    private String unit;
    private String securityDocName;
    private String otherEligibilityReqJson;
    private String productId;
    private String type;

    // Reference to OtherEligibilityReqModel
    private UUID otherEligibilityReqId;

    // Reference to ProductEligibilityCriteriaModel
    private UUID productEligibilityCriteriaId;

    // Reference to SecurityDocumentModel
    private UUID securityDocId;

}
