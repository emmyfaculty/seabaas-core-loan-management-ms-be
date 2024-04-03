package com.bazaratech.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class JournalResponseBodyDto {
    private String Value;
    private String RequestId;
    private String ErrorMessage;
    private boolean HasError;
    private String ResponseCode;
    private String ResponseDescription;
    private LocalDateTime RequestTime;
    private LocalDateTime ResponseTime;
    private Double ActivityTime;
    private boolean IsSuccess;
}
