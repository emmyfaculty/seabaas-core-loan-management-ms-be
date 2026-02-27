package co.peerless.seabaas.dto.mapper;

import co.peerless.seabaas.dto.response.DocumentUploadResponseDto;
import co.peerless.seabaas.model.lms.DocumentUploadModel;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

/**
 * Mapper for converting DocumentUploadModel entity to DocumentUploadResponseDto.
 */
@Component
public class DocumentUploadMapper {

    /**
     * Converts a DocumentUploadModel entity to DocumentUploadResponseDto.
     *
     * @param model The entity to convert
     * @return The DTO representation
     */
    public DocumentUploadResponseDto toDto(DocumentUploadModel model) {
        if (model == null) {
            return null;
        }

        return DocumentUploadResponseDto.builder()
                .id(model.getId())
                .documentId(model.getDocumentId())
                .key(model.getKey())
                .fileName(model.getFileName())
                .originalFilename(model.getOriginalFilename())
                .documentType(model.getDocumentType())
                .uploadType(model.getUploadType())
                .providerId(model.getProviderId())
                .providerName(model.getProviderName())
                .serviceName(model.getServiceName())
                .url(model.getUrl())
                .success(model.getSuccess())
                .message(model.getMessage())
                .tenantId(model.getTenantId())
                .createdBy(model.getCreatedBy())
                .createdById(model.getCreatedById())
                .dateCreated(model.getDateCreated())
                .build();
    }

    /**
     * Converts a Page of DocumentUploadModel entities to a Page of DocumentUploadResponseDto.
     *
     * @param modelPage The page of entities to convert
     * @return A page of DTOs
     */
    public Page<DocumentUploadResponseDto> toDto(Page<DocumentUploadModel> modelPage) {
        if (modelPage == null) {
            return null;
        }

        return modelPage.map(this::toDto);
    }
}
