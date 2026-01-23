package co.peerless.seabaas.client.dms;

import co.peerless.seabaas.configs.FeignMultipartConfig;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@FeignClient(
        name = "document-upload-api",
        url = "${client.integrations.document-management-endpoint}",
        configuration = FeignMultipartConfig.class
)
public interface DocumentUploadClient {

    @PostMapping(value = "${client.integrations.document-upload-uri}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    DocumentUploadResponse uploadDocument(
            @RequestPart("file") MultipartFile file,
            @RequestPart("providerName") String providerName,
            @RequestPart("documentType") String documentType,
            @RequestPart("serviceName") String serviceName,
            @RequestPart(value = "base64String", required = false) String base64String
    );
}
