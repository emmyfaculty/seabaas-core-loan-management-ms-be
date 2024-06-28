package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanDto;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@ToString
public class LoanModificationRequest {
    @NotNull(message = "loan Object cannot be null")
    private LoanDto loan;
    private List<UUID> collateral;
    private WaiverRequest waiverRequest;
}
