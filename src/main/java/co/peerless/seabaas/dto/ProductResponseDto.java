package co.peerless.seabaas.dto;

import co.peerless.seabaas.dto.request.PricingConfiguration;
import co.peerless.seabaas.dto.response.ChargeAndTaxResponse;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * DTO class for transferring Product data.
 *
 * Note: This class does not contain JPA annotations and database-related details.
 * It is meant to represent the data for transfer between layers.
 *
 * @author sakawabob
 */
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductResponseDto {
    private boolean status;
    private int responseCode;
    private String responseMessage;
    private ProductDataDto responseData;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProductDataDto {
        private UUID id;
        private String name;
        private String description;
        private String code;
        private String status;
        private String currency;
        private UUID currencyId;
        private double maxLoanTenure;
        private double minLoanTenure;
        private LoanTenorPeriod maxLoanTenurePeriod;
        private LoanTenorPeriod minLoanTenurePeriod;
        private BigDecimal minLoanPrincipal;
        private BigDecimal maxLoanPrincipal;
        private boolean isInterestRequired;
        private boolean hasPenalty;
        private BigDecimal minInterestRate;
        private BigDecimal maxInterestRate;
        private String customerCategory;
        private boolean allowMultipleReq;
        private boolean isDraft;
        @JsonProperty("isActive")
        private boolean isActive;
        private LocalDateTime dateCreated;
        private LocalDateTime lastModifiedDate;
        private boolean isDeleted;
        private UUID productCategoryId;
        private String productCategoryName;
        private UUID productTypeId;
        private String productTypeName;
        private String portfolioLimit;
        @JsonProperty("accountingEntry")
        private List<AccountingEntryDto> accountingEntries;
        @JsonProperty("productEligibilityCriteria")
        private ProductEligibilityCriteriaDto productEligibilityCriteria;
        @JsonProperty("chargeAndTaxResponse")

        private ChargeAndTaxResponse chargeAndTaxResponse;
        @JsonProperty("pricingConfiguration")
        private PricingConfiguration pricingConfiguration;
    }
}
