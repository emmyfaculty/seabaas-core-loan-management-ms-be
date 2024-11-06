package com.bazaratech.seabaas.client.account.fundsmanagement;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
@Builder
public class RemoveLienRequestDto {

    @JsonProperty("activeLienRequestId")
    private UUID activeLienRequestId;

    @JsonProperty("branchCode")
    private String branchCode;

    @JsonProperty("deletedBy")
    private String deletedBy;
}
