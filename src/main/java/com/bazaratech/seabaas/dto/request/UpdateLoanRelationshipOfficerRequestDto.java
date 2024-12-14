package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class UpdateLoanRelationshipOfficerRequestDto {

    @NotNull(message = "Relationship Officer Id cannot be null")
    private String relationshipOfficerId;

    @NotNull(message = "Relationship Officer name cannot be null")
    private String relationshipOfficerName;

    @NotNull(message = "Relationship Officer branch cannot be null")
    private String relationshipOfficerBranch;

    @NotNull(message = "Relationship Officer code cannot be null")
    private String relationshipOfficerCode;
}
