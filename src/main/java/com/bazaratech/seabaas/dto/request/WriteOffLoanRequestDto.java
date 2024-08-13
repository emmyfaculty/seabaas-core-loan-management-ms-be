package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.SupportingDocumentDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WriteOffLoanRequestDto {
    @NotEmpty(message = "Comment cannot be null or empty")
    private String comment;
    private boolean ShouldNotifyCustomer;
    @Valid
    private SupportingDocumentDto supportingDocument;
}
