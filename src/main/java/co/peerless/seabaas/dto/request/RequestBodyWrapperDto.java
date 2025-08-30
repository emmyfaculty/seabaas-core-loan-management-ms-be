package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.model.lms.AdditionalFacilityDetailsModel;
import co.peerless.seabaas.model.lms.LoanAssetModel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class RequestBodyWrapperDto {
    //private PermissionDto permission;
    //@Valid
    private LoanDto loan;
    private List<LoanAssetModel> collaterals;
    @Valid
    private List<ChargeRequestDto> charges;
    private AdditionalFacilityDetailsModel additionalFacilityDetails;
}
