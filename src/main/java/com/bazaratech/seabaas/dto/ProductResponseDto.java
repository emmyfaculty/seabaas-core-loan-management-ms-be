package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import lombok.Getter;
import lombok.Setter;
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
public class ProductResponseDto {
    private boolean status;
    private int responseCode;
    private String responseMessage;
    private ProductDataDto responseData;

    @Getter
    @Setter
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
        private List<AccountingEntryDto> accountingEntries;
    }
}
