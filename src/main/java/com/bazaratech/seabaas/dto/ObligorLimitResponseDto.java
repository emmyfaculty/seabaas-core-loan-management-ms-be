package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
public class ObligorLimitResponseDto {
    private boolean status;
    private int responseCode;
    private String responseMessage;
    private List<LimitResponseDataDto> responseData;

}
