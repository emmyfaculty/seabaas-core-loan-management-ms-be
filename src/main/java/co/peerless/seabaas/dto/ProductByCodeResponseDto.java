package co.peerless.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * DTO for product by code API response
 */
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductByCodeResponseDto {
    private String status;
    private String message;
    private ProductData data;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProductData {
        @JsonProperty("product_id")
        private UUID productId;

        @JsonProperty("product_type_id")
        private UUID productTypeId;

        private String name;
        private String code;

        @JsonProperty("product_category")
        private String productCategory;

        @JsonProperty("product_type_name")
        private String productTypeName;

        @JsonProperty("product_category_id")
        private UUID productCategoryId;

        @JsonProperty("parent_product_id")
        private UUID parentProductId;

        private String slogan;
        private String justification;
        private String currency;

        @JsonProperty("currency_id")
        private UUID currencyId;

        @JsonProperty("transaction_channels")
        private List<String> transactionChannels;

        @JsonProperty("product_life_cycle_start_date")
        private LocalDateTime productLifeCycleStartDate;

        @JsonProperty("product_life_cycle_end_date")
        private LocalDateTime productLifeCycleEndDate;

        private String description;
        private String approver;

        @JsonProperty("approver_id")
        private UUID approverId;

        @JsonProperty("approver_branch")
        private String approverBranch;

        private String status;

        @JsonProperty("hasPendingRequest")
        private Boolean hasPendingRequest;

        @JsonProperty("productStarted")
        private Boolean productStarted;

        @JsonProperty("productExpired")
        private Boolean productExpired;

        @JsonProperty("hasVariant")
        private Boolean hasVariant;

        @JsonProperty("created_at")
        private LocalDateTime createdAt;

        @JsonProperty("updated_at")
        private LocalDateTime updatedAt;

        @JsonProperty("created_by_id")
        private UUID createdById;

        @JsonProperty("created_by")
        private String createdBy;

        @JsonProperty("last_modified_by_id")
        private UUID lastModifiedById;

        @JsonProperty("last_modified_by")
        private String lastModifiedBy;

        @JsonProperty("tenant_id")
        private UUID tenantId;

        private String branch;

        @JsonProperty("transaction_limits")
        private List<Object> transactionLimits;

        @JsonProperty("product_operating_conditions")
        private List<OperatingCondition> productOperatingConditions;

        @JsonProperty("product_type")
        private ProductType productType;

        @JsonProperty("customer_information")
        private List<CustomerInformation> customerInformation;

        @JsonProperty("product_accounting_entries")
        private List<AccountingEntry> productAccountingEntries;

        @JsonProperty("pricing_configurations")
        private List<PricingConfiguration> pricingConfigurations;
    }

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OperatingCondition {
        @JsonProperty("product_operating_condition_id")
        private UUID productOperatingConditionId;

        @JsonProperty("min_opening_bal")
        private BigDecimal minOpeningBal;

        @JsonProperty("min_opert_bal")
        private BigDecimal minOpertBal;

        @JsonProperty("max_cum_bal")
        private BigDecimal maxCumBal;

        @JsonProperty("max_single_depst")
        private BigDecimal maxSingleDepst;

        @JsonProperty("max_cum_depst")
        private BigDecimal maxCumDepst;

        @JsonProperty("max_cum_withd_value")
        private BigDecimal maxCumWithdValue;

        @JsonProperty("max_cum_withd_period")
        private String maxCumWithdPeriod;

        @JsonProperty("max_single_withd")
        private BigDecimal maxSingleWithd;

        // Add other fields as needed
    }

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProductType {
        @JsonProperty("product_type_id")
        private UUID productTypeId;

        private String name;

        @JsonProperty("product_type")
        private String productType;

        private String description;

        @JsonProperty("product_category_id")
        private UUID productCategoryId;

        private String status;
    }

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CustomerInformation {
        @JsonProperty("customer_info_id")
        private UUID customerInfoId;

        @JsonProperty("customer_category")
        private String customerCategory;

        @JsonProperty("corporate_customer_type")
        private List<String> corporateCustomerType;

        @JsonProperty("individual_customer_type")
        private List<String> individualCustomerType;

        @JsonProperty("age_group_minimum")
        private Integer ageGroupMinimum;

        @JsonProperty("age_group_maximum")
        private Integer ageGroupMaximum;
    }

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AccountingEntry {
        @JsonProperty("product_accounting_entry_id")
        private UUID productAccountingEntryId;

        @JsonProperty("deposit_liability_ledger_id")
        private UUID depositLiabilityLedgerId;

        @JsonProperty("deposit_liability_ledger_name")
        private String depositLiabilityLedgerName;

        @JsonProperty("deposit_liability_ledger_code")
        private String depositLiabilityLedgerCode;

        @JsonProperty("interest_accural_ledger_id")
        private UUID interestAccuralLedgerId;

        @JsonProperty("interest_expense_ledger_id")
        private UUID interestExpenseLedgerId;

        // Add other fields as needed
    }

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PricingConfiguration {
        @JsonProperty("pricing_configuration_id")
        private UUID pricingConfigurationId;

        @JsonProperty("interest_accrual_mechanism")
        private String interestAccrualMechanism;

        @JsonProperty("interest_computation_days_method")
        private String interestComputationDaysMethod;

        @JsonProperty("interest_capitalization_interval")
        private String interestCapitalizationInterval;

        @JsonProperty("interest_rates")
        private List<InterestRate> interestRates;

        @JsonProperty("enabled_overdraft")
        private Boolean enabledOverdraft;

        @JsonProperty("overdraft_product_id")
        private UUID overdraftProductId;
    }

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InterestRate {
        @JsonProperty("minimum_account_balance")
        private BigDecimal minimumAccountBalance;

        @JsonProperty("maximum_account_balance")
        private BigDecimal maximumAccountBalance;

        @JsonProperty("interest_rate_percentage")
        private BigDecimal interestRatePercentage;
    }
}
