package co.peerless.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CustomDateRange {

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;

    @Positive(message = "daysInTenor must be a positive integer")
    private Integer daysInTenor;

}
