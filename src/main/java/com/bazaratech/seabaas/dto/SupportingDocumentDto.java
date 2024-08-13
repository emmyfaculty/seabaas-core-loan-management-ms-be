package com.bazaratech.seabaas.dto;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.util.UUID;

@Getter
@Setter
public class SupportingDocumentDto {

    @NotEmpty(message = "File Url cannot be null or empty")
    private String url;
    @NotEmpty(message = "File Url cannot be null or empty")
    private String fileName;
    @NotNull(message = "document reference ID cannot be null")
    private UUID documentReferenceId;
}
