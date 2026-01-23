package co.peerless.seabaas.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentUploadResponse {
    private boolean success;
    private String message;
    private DocumentData data;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentData {
        private String key;
        private String fileName;
        private String originalFilename;
        private String documentType;
        private String providerId;
        private String providerName;
        private String serviceName;
        private String id;
        private String url;
        private String blobString;
    }
}
