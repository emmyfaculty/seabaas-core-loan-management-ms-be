package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.LedgerTypeEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ImpactedLedgerDto {

    @NotNull(message = "GL class cannot be null")
    @JsonProperty("gl_class")
    @Builder.Default
    private LedgerTypeEnum glClass = LedgerTypeEnum.Revenue;

    @NotNull(message = "Ledger Id cannot be null")
    @JsonProperty("ledger_id")
    private UUID ledgerId;

    @NotNull(message = "Ledger name cannot be null")
    @JsonProperty("ledger_name")
    private String ledgerName;

    @NotNull(message = "Ledger code cannot be null")
    @JsonProperty("ledger_code")
    private String ledgerCode;

    @JsonProperty("balance_impact")
    private String balanceImpact;

    @NotNull(message = "Ledger allocation cannot be null")
    @JsonProperty("allocation")
    private Integer allocation;

    @JsonProperty("created_by")
    private String createdBy;

    @JsonProperty("created_by_id")
    private String createdById;

    @JsonProperty("created_at")
    private String createdAt;

    @JsonProperty("last_modified_by")
    private String lastModifiedBy;

    @JsonProperty("last_modified_by_id")
    private String lastModifiedById;

    @JsonProperty("updated_at")
    private String updatedAt;

    @JsonProperty("charge_id")
    private String chargeId;
}
