package com.bazaratech.seabaas.dto.request;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeRequestDtoWrapper {

    @JsonProperty("chargeRequests")
    private List<ChargeRequestDto> charges;
}
