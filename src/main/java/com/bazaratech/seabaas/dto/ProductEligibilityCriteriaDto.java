package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductEligibilityCriteriaDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String status;
    private String earnType;
    private BigDecimal earnValue;
    private Integer earnPeriodValue;
    private String earnPeriod;
    private boolean requireEarning;
    private boolean requireEquityContrib;
    private String equityContribType;
    private BigDecimal contributionValueFrom;
    private BigDecimal contributionValueTo;
    private boolean requireSecurity;
    private boolean requireOtherEligibilityCriteria;
    private boolean hasEligibility;
    private boolean requireDebtServiceThreshold;
    private int debtServiceValue;
    @JsonProperty("eligibilityCriteriaSecurityDocs")
    private Collection<EligibilityCriteriaSecurityDocs> eligibilityCriteriaSecurityDocs;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EligibilityCriteriaSecurityDocs{

        private UUID id;
        private String securityDocumentId;
        private int securityDocValue;
        private String securityDocType;
        private String securityDocName;
    }

}

