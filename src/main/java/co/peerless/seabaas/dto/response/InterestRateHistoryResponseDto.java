package co.peerless.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class InterestRateHistoryResponseDto {

    private UUID loanId;

    private BigDecimal oldRate;

    private BigDecimal newRate;

    private String initiatedBy;

    private LocalDateTime createdTime;
}
