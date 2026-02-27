package co.peerless.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeApplicableTaxWrapperDto {

    @JsonProperty("charge_applicable_taxes")
    @NotNull(message = "charge_applicable_taxes cannot be null")
    @Valid
    private List<ChargeApplicableTaxDto> chargeApplicableTaxes;

    // Optional: if you ever care about these fields, you can map them too:
    @JsonProperty("charge_applicable_tax_id")
    private UUID chargeApplicableTaxId;

    @JsonProperty("created_by_id")
    private UUID createdById;

    @JsonProperty("created_by")
    private String createdBy;

    @JsonProperty("deleted_at")
    private String deletedAt;

    @JsonProperty("tenant_id")
    private UUID tenantId;

    @JsonProperty("branch")
    private String branch;

    @JsonProperty("created_at")
    private String createdAt;

    @JsonProperty("updated_at")
    private String updatedAt;

    @JsonProperty("charge_id")
    private UUID chargeId;
}
