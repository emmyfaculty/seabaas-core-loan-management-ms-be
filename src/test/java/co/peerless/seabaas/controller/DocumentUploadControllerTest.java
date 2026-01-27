package co.peerless.seabaas.controller;

import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.DocumentUploadModel;
import co.peerless.seabaas.services.DocumentUploadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.sql.Timestamp;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentUploadControllerTest {

    @Mock
    private DocumentUploadService documentUploadService;

    @InjectMocks
    private DocumentUploadController documentUploadController;

    @Nested
    @DisplayName("Document Upload Endpoint Tests")
    class DocumentUploadTests {

        private MultipartFile templateFile;

        @BeforeEach
        void setUp() {
            templateFile = new MockMultipartFile(
                    "file",
                    "Bulk Loan Booking Template.csv",
                    "text/csv",
                    "Account number,Customer id,Loan product id".getBytes()
            );
        }

        @Test
        @DisplayName("Should successfully upload document with upload type")
        void uploadDocument_Success() {
            DocumentUploadModel savedDocument = DocumentUploadModel.builder()
                    .id(UUID.randomUUID())
                    .documentId("81318176-6841-4d92-8ce2-75ccbfb8a6ed")
                    .key("mandate/b6fd9f8e-0933-4edb-8dde-3a7c73b87a31.csv")
                    .fileName("b6fd9f8e-0933-4edb-8dde-3a7c73b87a31.csv")
                    .originalFilename("Bulk Loan Booking Template.csv")
                    .documentType("Others")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .providerName("AWS_S3")
                    .serviceName("loan management")
                    .url("https://develop-document-management.core.bepeerless.co/api/v1/docs/view/81318176-6841-4d92-8ce2-75ccbfb8a6ed")
                    .success(true)
                    .message("File uploaded successfully")
                    .dateCreated(new Timestamp(System.currentTimeMillis()))
                    .build();

            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenReturn(savedDocument);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadModel>> response =
                    documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            "BULK_LOAN_TEMPLATE",
                            null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            DocumentUploadModel data = response.getBody().getData();
            assertTrue(data.getSuccess());
            assertEquals("File uploaded successfully", data.getMessage());
            assertEquals("81318176-6841-4d92-8ce2-75ccbfb8a6ed", data.getDocumentId());
            assertEquals("Bulk Loan Booking Template.csv", data.getOriginalFilename());
            assertEquals("AWS_S3", data.getProviderName());
            assertEquals("BULK_LOAN_TEMPLATE", data.getUploadType());

            verify(documentUploadService).uploadAndSaveDocument(
                    eq(templateFile),
                    eq("AWS_S3"),
                    eq("Others"),
                    eq("loan management"),
                    eq(null),
                    eq("BULK_LOAN_TEMPLATE")
            );
        }

        @Test
        @DisplayName("Should successfully upload document with base64String")
        void uploadDocument_WithBase64String() {
            DocumentUploadModel savedDocument = DocumentUploadModel.builder()
                    .id(UUID.randomUUID())
                    .documentId("test-id")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .success(true)
                    .build();

            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenReturn(savedDocument);

            String base64String = "SGVsbG8gV29ybGQ=";

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadModel>> response =
                    documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            "BULK_LOAN_TEMPLATE",
                            base64String
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());

            verify(documentUploadService).uploadAndSaveDocument(
                    eq(templateFile),
                    eq("AWS_S3"),
                    eq("Others"),
                    eq("loan management"),
                    eq(base64String),
                    eq("BULK_LOAN_TEMPLATE")
            );
        }

        @Test
        @DisplayName("Should throw BadRequestException when document upload fails")
        void uploadDocument_DocumentUploadFailure() {
            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenThrow(new RuntimeException("Connection refused"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            "BULK_LOAN_TEMPLATE",
                            null
                    ));

            assertTrue(thrown.getMessage().contains("Error uploading document"));
            verify(documentUploadService).uploadAndSaveDocument(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Should propagate BadRequestException from service")
        void uploadDocument_ServiceBadRequest() {
            BadRequestException exception = new BadRequestException("Failed to upload document: Invalid document type");
            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenThrow(exception);

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "InvalidType",
                            "loan management",
                            "BULK_LOAN_TEMPLATE",
                            null
                    ));

            assertEquals("Failed to upload document: Invalid document type", thrown.getMessage());
        }

        @Test
        @DisplayName("Should return correct response status")
        void uploadDocument_CorrectResponseStatus() {
            DocumentUploadModel savedDocument = DocumentUploadModel.builder()
                    .id(UUID.randomUUID())
                    .documentId("test-id")
                    .success(true)
                    .build();

            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenReturn(savedDocument);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadModel>> response =
                    documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            "BULK_LOAN_TEMPLATE",
                            null
                    );

            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }

        @Test
        @DisplayName("Should successfully upload document with different upload type")
        void uploadDocument_DifferentUploadType() {
            DocumentUploadModel savedDocument = DocumentUploadModel.builder()
                    .id(UUID.randomUUID())
                    .documentId("doc-id")
                    .uploadType("SUPPORTING_DOCUMENT")
                    .success(true)
                    .build();

            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenReturn(savedDocument);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadModel>> response =
                    documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            "SUPPORTING_DOCUMENT",
                            null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("SUPPORTING_DOCUMENT", response.getBody().getData().getUploadType());

            verify(documentUploadService).uploadAndSaveDocument(
                    eq(templateFile),
                    eq("AWS_S3"),
                    eq("Others"),
                    eq("loan management"),
                    eq(null),
                    eq("SUPPORTING_DOCUMENT")
            );
        }
    }

    @Nested
    @DisplayName("Get Latest Bulk Loan Template Endpoint Tests")
    class GetLatestBulkLoanTemplateTests {

        @Test
        @DisplayName("Should successfully get latest bulk loan template")
        void getLatestBulkLoanTemplate_Success() {
            DocumentUploadModel latestTemplate = DocumentUploadModel.builder()
                    .id(UUID.randomUUID())
                    .documentId("latest-doc-id")
                    .key("mandate/latest-template.csv")
                    .fileName("latest-template.csv")
                    .originalFilename("Bulk Loan Booking Template.csv")
                    .documentType("Others")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .providerName("AWS_S3")
                    .serviceName("loan management")
                    .url("https://example.com/docs/view/latest-doc-id")
                    .success(true)
                    .message("File uploaded successfully")
                    .dateCreated(new Timestamp(System.currentTimeMillis()))
                    .build();

            when(documentUploadService.getLatestBulkLoanTemplate())
                    .thenReturn(latestTemplate);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadModel>> response =
                    documentUploadController.getLatestBulkLoanTemplate();

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            DocumentUploadModel data = response.getBody().getData();
            assertEquals("latest-doc-id", data.getDocumentId());
            assertEquals("BULK_LOAN_TEMPLATE", data.getUploadType());
            assertEquals("Bulk Loan Booking Template.csv", data.getOriginalFilename());

            verify(documentUploadService).getLatestBulkLoanTemplate();
        }

        @Test
        @DisplayName("Should throw BadRequestException when no template found")
        void getLatestBulkLoanTemplate_NotFound() {
            when(documentUploadService.getLatestBulkLoanTemplate())
                    .thenThrow(new BadRequestException("No bulk loan template found"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.getLatestBulkLoanTemplate());

            assertEquals("No bulk loan template found", thrown.getMessage());
            verify(documentUploadService).getLatestBulkLoanTemplate();
        }

        @Test
        @DisplayName("Should handle unexpected service errors")
        void getLatestBulkLoanTemplate_UnexpectedError() {
            when(documentUploadService.getLatestBulkLoanTemplate())
                    .thenThrow(new RuntimeException("Database error"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.getLatestBulkLoanTemplate());

            assertTrue(thrown.getMessage().contains("Error fetching latest bulk loan template"));
        }

        @Test
        @DisplayName("Should return correct response status")
        void getLatestBulkLoanTemplate_CorrectResponseStatus() {
            DocumentUploadModel latestTemplate = DocumentUploadModel.builder()
                    .id(UUID.randomUUID())
                    .documentId("test-id")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .success(true)
                    .build();

            when(documentUploadService.getLatestBulkLoanTemplate())
                    .thenReturn(latestTemplate);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadModel>> response =
                    documentUploadController.getLatestBulkLoanTemplate();

            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }
    }
}
