package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.model.lms.AdditionalFacilityDetailsModel;
import co.peerless.seabaas.model.lms.LoanAssetModel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.List;

@Getter
@Setter
@ToString
public class LoanModificationRequest {
    @NotNull(message = "loan Object cannot be null")
    @Valid
    private LoanDto loan;
    private List<LoanAssetModel> collateral;
    private WaiverRequest waiverRequest;
    private AdditionalFacilityDetailsModel additionalFacilityDetails;
}
