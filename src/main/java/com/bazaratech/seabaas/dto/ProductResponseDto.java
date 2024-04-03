package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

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
        private String id;
        private String name;
        private String description;
        private String code;
        private String currency;
        private String currencyId;
        private int maxLoanTenure;
        private int minLoanTenure;
        private String repaymentFrequency;
        private int minLoanPrincipal;
        private int maxLoanPrincipal;
        private boolean isInterestRequired;
        private boolean hasPenalty;
        private int minInterestRate;
        private int maxInterestRate;
        private boolean allowMultipleReq;
        private boolean isDraft;
        private boolean isActive;
        private UUID productCategoryId;
        private List<AccountingEntryDto> accountingEntries;
    }
}
