package com.bazaratech.seabaas.QATest;

import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class Products {

    private List<ProductDataDto> products;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProductDataDto {
        private UUID id;
        private String name;
        private String description;
        private String code;
        private String currency;
        private UUID currencyId;
        private int maxLoanTenure;
        private int minLoanTenure;
        private LoanTenorPeriod maxLoanTenurePeriod;
        private LoanTenorPeriod minLoanTenurePeriod;
        private double minLoanPrincipal;
        private double maxLoanPrincipal;
        private boolean isInterestRequired;
        private boolean hasPenalty;
        private double minInterestRate;
        private double maxInterestRate;
        private boolean allowMultipleReq;
        private boolean isDraft;
        private boolean isActive;
        private LocalDateTime dateCreated;
        private LocalDateTime lastModifiedDate;
        private boolean isDeleted;
        private UUID productCategoryId;
        @JsonProperty("accountingEntry")
        private List<AccountingEntryDto> accountingEntry;
    }
}