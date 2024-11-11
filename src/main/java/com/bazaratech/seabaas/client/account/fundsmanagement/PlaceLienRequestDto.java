package com.bazaratech.seabaas.client.account.fundsmanagement;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
@Builder
public class PlaceLienRequestDto {

    @JsonProperty("accountNo")
    private String accountNo;

    @JsonProperty("branchCode")
    private String branchCode;

    @JsonProperty("lienAmount")
    private BigDecimal lienAmount;

    @JsonProperty("lienPurpose")
    private String lienPurpose;

    @JsonProperty("channel")
    private String channel;

    @JsonProperty("document")
    private String document;

    @JsonProperty("startDate")
    private LocalDateTime startDate;

    @JsonProperty("endDate")
    private LocalDateTime endDate;

    @JsonProperty("requestedBy")
    private String requestedBy;

    @JsonProperty("transactionDate")
    private String transactionDate;

    @JsonProperty("bankName")
    private String bankName;

    @JsonProperty("reason")
    private String reason;

    @JsonProperty("category")
    private String category;

}
