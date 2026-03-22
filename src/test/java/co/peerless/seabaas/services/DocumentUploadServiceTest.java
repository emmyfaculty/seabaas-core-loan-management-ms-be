package co.peerless.seabaas.services;

import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.mapper.DocumentUploadMapper;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.model.lms.DocumentUploadModel;
import co.peerless.seabaas.repository.lms.DocumentUploadRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentUploadServiceTest {

    @Mock
    private DocumentUploadClient documentUploadClient;

    @Mock
    private DocumentUploadRepository documentUploadRepository;

    @Mock
    private DocumentUploadMapper documentUploadMapper;

    @Mock
    private LoggerUtil loggerUtil;

    @Test
    @DisplayName("Should save DB document with upload type based file name")
    void saveDocumentToDatabase_UsesUploadTypeFileName() {
        DocumentUploadService service = new DocumentUploadService(
                documentUploadClient,
                documentUploadRepository,
                documentUploadMapper,
                "http://localhost:8080"
        );
        ReflectionTestUtils.setField(service, "log", loggerUtil);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "template.csv",
                "text/csv",
                "sample".getBytes()
        );

        UserProfileDto userProfile = new UserProfileDto();
        userProfile.setId(UUID.randomUUID());
        userProfile.setFirstname("Test");
        userProfile.setLastname("User");
        userProfile.setTenant_id("tenant-1");

        when(documentUploadRepository.save(any())).thenAnswer(invocation -> {
            DocumentUploadModel model = invocation.getArgument(0);
            if (model.getId() == null) {
                model.setId(UUID.randomUUID());
            }
            return model;
        });

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfile);

            DocumentUploadModel saved = service.saveDocumentToDatabase(
                    file,
                    "AWS_S3",
                    "Others",
                    "loan management",
                    null,
                    "BULK_LOAN_LIQUIDATION_TEMPLATE"
            );

            assertEquals("BULK_LOAN_LIQUIDATION_TEMPLATE.csv", saved.getFileName());
            assertEquals("template.csv", saved.getOriginalFilename());
            assertTrue(saved.getUrl().endsWith("/api/v1/documents/download/" + saved.getId()));
        }
    }

    @Test
    @DisplayName("Should rename uploaded file using upload type")
    void uploadAndSaveDocument_UsesUploadTypeFileName() {
        DocumentUploadService service = new DocumentUploadService(
                documentUploadClient,
                documentUploadRepository,
                documentUploadMapper,
                "http://localhost:8080"
        );
        ReflectionTestUtils.setField(service, "log", loggerUtil);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "template.csv",
                "text/csv",
                "sample".getBytes()
        );

        UserProfileDto userProfile = new UserProfileDto();
        userProfile.setId(UUID.randomUUID());
        userProfile.setFirstname("Test");
        userProfile.setLastname("User");
        userProfile.setTenant_id("tenant-1");

        DocumentUploadResponse response = DocumentUploadResponse.builder()
                .success(true)
                .message("Uploaded")
                .data(DocumentUploadResponse.DocumentData.builder()
                        .id("doc-1")
                        .fileName("BULK_LOAN_LIQUIDATION_TEMPLATE.csv")
                        .originalFilename("BULK_LOAN_LIQUIDATION_TEMPLATE.csv")
                        .build())
                .build();

        when(documentUploadClient.uploadDocument(any(), eq("AWS_S3"), eq("Others"), eq("loan management"), eq("")))
                .thenReturn(response);

        when(documentUploadRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfile);

            DocumentUploadModel saved = service.uploadAndSaveDocument(
                    file,
                    "AWS_S3",
                    "Others",
                    "loan management",
                    null,
                    "BULK_LOAN_LIQUIDATION_TEMPLATE"
            );

            assertEquals("BULK_LOAN_LIQUIDATION_TEMPLATE.csv", saved.getFileName());
            verify(documentUploadClient, atLeastOnce()).uploadDocument(
                    argThat(uploadedFile -> "BULK_LOAN_LIQUIDATION_TEMPLATE.csv".equals(uploadedFile.getOriginalFilename())),
                    eq("AWS_S3"),
                    eq("Others"),
                    eq("loan management"),
                    eq("")
            );
        }
    }
}
