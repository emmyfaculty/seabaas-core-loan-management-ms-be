package co.peerless.seabaas.controller;

import co.peerless.seabaas.dto.mapper.DocumentUploadMapper;
import co.peerless.seabaas.dto.request.DocumentSearchRequest;
import co.peerless.seabaas.dto.response.DocumentUploadResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.DocumentUploadType;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;

import java.sql.Timestamp;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentUploadControllerTest {

    @Mock
    private DocumentUploadService documentUploadService;

    @Mock
    private DocumentUploadMapper documentUploadMapper;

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
            UUID documentUuid = UUID.randomUUID();
            DocumentUploadModel savedDocument = DocumentUploadModel.builder()
                    .id(documentUuid)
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

            DocumentUploadResponseDto responseDto = DocumentUploadResponseDto.builder()
                    .id(documentUuid)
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
            when(documentUploadMapper.toDto(savedDocument)).thenReturn(responseDto);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> response =
                    documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            DocumentUploadType.BULK_LOAN_TEMPLATE,
                            false,
                            null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            DocumentUploadResponseDto data = response.getBody().getData();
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
            verify(documentUploadMapper).toDto(savedDocument);
        }

        @Test
        @DisplayName("Should successfully upload document with base64String")
        void uploadDocument_WithBase64String() {
            UUID documentUuid = UUID.randomUUID();
            DocumentUploadModel savedDocument = DocumentUploadModel.builder()
                    .id(documentUuid)
                    .documentId("test-id")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .success(true)
                    .build();

            DocumentUploadResponseDto responseDto = DocumentUploadResponseDto.builder()
                    .id(documentUuid)
                    .documentId("test-id")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .success(true)
                    .build();

            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenReturn(savedDocument);
            when(documentUploadMapper.toDto(savedDocument)).thenReturn(responseDto);

            String base64String = "SGVsbG8gV29ybGQ=";

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> response =
                    documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            DocumentUploadType.BULK_LOAN_TEMPLATE,
                            false,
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
            verify(documentUploadMapper).toDto(savedDocument);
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
                            DocumentUploadType.BULK_LOAN_TEMPLATE,
                            false,
                            null
                    ));

            assertTrue(thrown.getMessage().contains("Error processing document"));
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
                            DocumentUploadType.BULK_LOAN_TEMPLATE,
                            false,
                            null
                    ));

            assertEquals("Failed to upload document: Invalid document type", thrown.getMessage());
        }

        @Test
        @DisplayName("Should return correct response status")
        void uploadDocument_CorrectResponseStatus() {
            UUID documentUuid = UUID.randomUUID();
            DocumentUploadModel savedDocument = DocumentUploadModel.builder()
                    .id(documentUuid)
                    .documentId("test-id")
                    .success(true)
                    .build();

            DocumentUploadResponseDto responseDto = DocumentUploadResponseDto.builder()
                    .id(documentUuid)
                    .documentId("test-id")
                    .success(true)
                    .build();

            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenReturn(savedDocument);
            when(documentUploadMapper.toDto(savedDocument)).thenReturn(responseDto);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> response =
                    documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            DocumentUploadType.BULK_LOAN_TEMPLATE,
                            false,
                            null
                    );

            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }

        @Test
        @DisplayName("Should successfully upload document with OTHERS upload type")
        void uploadDocument_DifferentUploadType() {
            UUID documentUuid = UUID.randomUUID();
            DocumentUploadModel savedDocument = DocumentUploadModel.builder()
                    .id(documentUuid)
                    .documentId("doc-id")
                    .uploadType("OTHERS")
                    .success(true)
                    .build();

            DocumentUploadResponseDto responseDto = DocumentUploadResponseDto.builder()
                    .id(documentUuid)
                    .documentId("doc-id")
                    .uploadType("OTHERS")
                    .success(true)
                    .build();

            when(documentUploadService.uploadAndSaveDocument(any(), any(), any(), any(), any(), any()))
                    .thenReturn(savedDocument);
            when(documentUploadMapper.toDto(savedDocument)).thenReturn(responseDto);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> response =
                    documentUploadController.uploadDocument(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            DocumentUploadType.OTHERS,
                            false,
                            null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("OTHERS", response.getBody().getData().getUploadType());

            verify(documentUploadService).uploadAndSaveDocument(
                    eq(templateFile),
                    eq("AWS_S3"),
                    eq("Others"),
                    eq("loan management"),
                    eq(null),
                    eq("OTHERS")
            );
            verify(documentUploadMapper).toDto(savedDocument);
        }
    }

    @Nested
    @DisplayName("Get Latest Bulk Loan Template Endpoint Tests")
    class GetLatestBulkLoanTemplateTests {

        private HttpServletRequest requestWithUploadType(String... uploadTypes) {
            HttpServletRequest request = mock(HttpServletRequest.class);
            when(request.getParameterValues("uploadType")).thenReturn(uploadTypes);
            return request;
        }

        @Test
        @DisplayName("Should successfully get latest bulk loan template")
        void getLatestBulkLoanTemplate_Success() {
            UUID documentUuid = UUID.randomUUID();
            DocumentUploadModel latestTemplate = DocumentUploadModel.builder()
                    .id(documentUuid)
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

            DocumentUploadResponseDto responseDto = DocumentUploadResponseDto.builder()
                    .id(documentUuid)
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

            when(documentUploadService.getLatestDocumentByUploadType("BULK_LOAN_TEMPLATE"))
                    .thenReturn(latestTemplate);
            when(documentUploadMapper.toDto(latestTemplate)).thenReturn(responseDto);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> response =
                    documentUploadController.getLatestBulkLoanTemplate("BULK_LOAN_TEMPLATE", requestWithUploadType("BULK_LOAN_TEMPLATE"));

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            DocumentUploadResponseDto data = response.getBody().getData();
            assertEquals("latest-doc-id", data.getDocumentId());
            assertEquals("BULK_LOAN_TEMPLATE", data.getUploadType());
            assertEquals("Bulk Loan Booking Template.csv", data.getOriginalFilename());

            verify(documentUploadService).getLatestDocumentByUploadType("BULK_LOAN_TEMPLATE");
            verify(documentUploadMapper).toDto(latestTemplate);
        }

        @Test
        @DisplayName("Should throw BadRequestException when no template found")
        void getLatestBulkLoanTemplate_NotFound() {
            when(documentUploadService.getLatestDocumentByUploadType("BULK_LOAN_TEMPLATE"))
                    .thenThrow(new BadRequestException("No document found for upload type: BULK_LOAN_TEMPLATE"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.getLatestBulkLoanTemplate("BULK_LOAN_TEMPLATE", requestWithUploadType("BULK_LOAN_TEMPLATE")));

            assertEquals("No document found for upload type: BULK_LOAN_TEMPLATE", thrown.getMessage());
            verify(documentUploadService).getLatestDocumentByUploadType("BULK_LOAN_TEMPLATE");
        }

        @Test
        @DisplayName("Should handle unexpected service errors")
        void getLatestBulkLoanTemplate_UnexpectedError() {
            when(documentUploadService.getLatestDocumentByUploadType("BULK_LOAN_TEMPLATE"))
                    .thenThrow(new RuntimeException("Database error"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.getLatestBulkLoanTemplate("BULK_LOAN_TEMPLATE", requestWithUploadType("BULK_LOAN_TEMPLATE")));

            assertTrue(thrown.getMessage().contains("Error fetching latest template"));
        }

        @Test
        @DisplayName("Should return correct response status")
        void getLatestBulkLoanTemplate_CorrectResponseStatus() {
            UUID documentUuid = UUID.randomUUID();
            DocumentUploadModel latestTemplate = DocumentUploadModel.builder()
                    .id(documentUuid)
                    .documentId("test-id")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .success(true)
                    .build();

            DocumentUploadResponseDto responseDto = DocumentUploadResponseDto.builder()
                    .id(documentUuid)
                    .documentId("test-id")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .success(true)
                    .build();

            when(documentUploadService.getLatestDocumentByUploadType("BULK_LOAN_TEMPLATE"))
                    .thenReturn(latestTemplate);
            when(documentUploadMapper.toDto(latestTemplate)).thenReturn(responseDto);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> response =
                    documentUploadController.getLatestBulkLoanTemplate("BULK_LOAN_TEMPLATE", requestWithUploadType("BULK_LOAN_TEMPLATE"));

            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }

        @Test
        @DisplayName("Should use provided upload type when fetching latest template")
        void getLatestBulkLoanTemplate_UsesProvidedUploadType() {
            UUID documentUuid = UUID.randomUUID();
            DocumentUploadModel latestTemplate = DocumentUploadModel.builder()
                    .id(documentUuid)
                    .documentId("latest-liquidation-template-id")
                    .uploadType("BULK_LOAN_LIQUIDATION_TEMPLATE")
                    .success(true)
                    .build();

            DocumentUploadResponseDto responseDto = DocumentUploadResponseDto.builder()
                    .id(documentUuid)
                    .documentId("latest-liquidation-template-id")
                    .uploadType("BULK_LOAN_LIQUIDATION_TEMPLATE")
                    .success(true)
                    .build();

            when(documentUploadService.getLatestDocumentByUploadType("BULK_LOAN_LIQUIDATION_TEMPLATE"))
                    .thenReturn(latestTemplate);
            when(documentUploadMapper.toDto(latestTemplate)).thenReturn(responseDto);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> response =
                    documentUploadController.getLatestBulkLoanTemplate("BULK_LOAN_LIQUIDATION_TEMPLATE", requestWithUploadType("BULK_LOAN_LIQUIDATION_TEMPLATE"));

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("BULK_LOAN_LIQUIDATION_TEMPLATE", response.getBody().getData().getUploadType());
            verify(documentUploadService).getLatestDocumentByUploadType("BULK_LOAN_LIQUIDATION_TEMPLATE");
        }

        @Test
        @DisplayName("Should use last uploadType when multiple params passed")
        void getLatestBulkLoanTemplate_UsesLastWhenMultipleParams() {
            UUID documentUuid = UUID.randomUUID();
            DocumentUploadModel latestTemplate = DocumentUploadModel.builder()
                    .id(documentUuid)
                    .documentId("latest-interest-rate-template-id")
                    .uploadType("BULK_LOAN_INTEREST_RATE_CHANGE_TEMPLATE")
                    .success(true)
                    .build();

            DocumentUploadResponseDto responseDto = DocumentUploadResponseDto.builder()
                    .id(documentUuid)
                    .documentId("latest-interest-rate-template-id")
                    .uploadType("BULK_LOAN_INTEREST_RATE_CHANGE_TEMPLATE")
                    .success(true)
                    .build();

            when(documentUploadService.getLatestDocumentByUploadType("BULK_LOAN_INTEREST_RATE_CHANGE_TEMPLATE"))
                    .thenReturn(latestTemplate);
            when(documentUploadMapper.toDto(latestTemplate)).thenReturn(responseDto);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> response =
                    documentUploadController.getLatestBulkLoanTemplate("BULK_LOAN_TEMPLATE",
                            requestWithUploadType("BULK_LOAN_TEMPLATE", "BULK_LOAN_INTEREST_RATE_CHANGE_TEMPLATE"));

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("BULK_LOAN_INTEREST_RATE_CHANGE_TEMPLATE", response.getBody().getData().getUploadType());
            verify(documentUploadService).getLatestDocumentByUploadType("BULK_LOAN_INTEREST_RATE_CHANGE_TEMPLATE");
        }

        @Test
        @DisplayName("Should throw BadRequestException for invalid uploadType")
        void getLatestBulkLoanTemplate_InvalidUploadType() {
            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.getLatestBulkLoanTemplate("INVALID_TYPE", requestWithUploadType("INVALID_TYPE")));

            assertTrue(thrown.getMessage().contains("Invalid uploadType"));
            assertTrue(thrown.getMessage().contains("INVALID_TYPE"));
            verify(documentUploadService, never()).getLatestDocumentByUploadType(any());
        }
    }

    @Nested
    @DisplayName("Download Saved Document Endpoint Tests")
    class DownloadSavedDocumentTests {

        @Test
        @DisplayName("Should use bulk loan booking label for bulk loan template downloads")
        void downloadSavedDocument_UsesBulkLoanBookingFilename() {
            UUID documentId = UUID.randomUUID();
            DocumentUploadModel model = DocumentUploadModel.builder()
                    .id(documentId)
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .originalFilename("template.csv")
                    .fileName("stored-template.csv")
                    .build();

            when(documentUploadService.getDocumentUploadById(documentId)).thenReturn(model);
            when(documentUploadService.getSavedDocumentBytes(documentId)).thenReturn("test".getBytes());

            ResponseEntity<byte[]> response = documentUploadController.downloadSavedDocument(documentId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("attachment; filename=\"Bulk loan booking.csv\"",
                    response.getHeaders().getFirst("Content-Disposition"));
            assertArrayEquals("test".getBytes(), response.getBody());
        }

        @Test
        @DisplayName("Should use bulk loan liquidation label for liquidation template downloads")
        void downloadSavedDocument_UsesBulkLoanLiquidationFilename() {
            UUID documentId = UUID.randomUUID();
            DocumentUploadModel model = DocumentUploadModel.builder()
                    .id(documentId)
                    .uploadType("BULK_LOAN_LIQUIDATION_TEMPLATE")
                    .originalFilename("template.csv")
                    .fileName("stored-template.csv")
                    .build();

            when(documentUploadService.getDocumentUploadById(documentId)).thenReturn(model);
            when(documentUploadService.getSavedDocumentBytes(documentId)).thenReturn("test".getBytes());

            ResponseEntity<byte[]> response = documentUploadController.downloadSavedDocument(documentId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("attachment; filename=\"Bulk loan liquidation.csv\"",
                    response.getHeaders().getFirst("Content-Disposition"));
            assertArrayEquals("test".getBytes(), response.getBody());
        }

        @Test
        @DisplayName("Should use interest rate modification label for interest change template downloads")
        void downloadSavedDocument_UsesInterestRateModificationFilename() {
            UUID documentId = UUID.randomUUID();
            DocumentUploadModel model = DocumentUploadModel.builder()
                    .id(documentId)
                    .uploadType("BULK_LOAN_INTEREST_RATE_CHANGE_TEMPLATE")
                    .originalFilename("template.csv")
                    .fileName("stored-template.csv")
                    .build();

            when(documentUploadService.getDocumentUploadById(documentId)).thenReturn(model);
            when(documentUploadService.getSavedDocumentBytes(documentId)).thenReturn("test".getBytes());

            ResponseEntity<byte[]> response = documentUploadController.downloadSavedDocument(documentId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("attachment; filename=\"Bulk loan interest rate modification.csv\"",
                    response.getHeaders().getFirst("Content-Disposition"));
            assertArrayEquals("test".getBytes(), response.getBody());
        }

        @Test
        @DisplayName("Should fall back to original filename for other upload types")
        void downloadSavedDocument_FallsBackToOriginalFilename() {
            UUID documentId = UUID.randomUUID();
            DocumentUploadModel model = DocumentUploadModel.builder()
                    .id(documentId)
                    .uploadType("OTHERS")
                    .originalFilename("customer-supporting-doc.pdf")
                    .fileName("stored-template.pdf")
                    .build();

            when(documentUploadService.getDocumentUploadById(documentId)).thenReturn(model);
            when(documentUploadService.getSavedDocumentBytes(documentId)).thenReturn("test".getBytes());

            ResponseEntity<byte[]> response = documentUploadController.downloadSavedDocument(documentId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("attachment; filename=\"customer-supporting-doc.pdf\"",
                    response.getHeaders().getFirst("Content-Disposition"));
            assertArrayEquals("test".getBytes(), response.getBody());
        }
    }

    @Nested
    @DisplayName("Search Documents Endpoint Tests")
    class SearchDocumentsTests {

        @Test
        @DisplayName("Should successfully search documents with all criteria")
        void searchDocuments_WithAllCriteria() {
            UUID doc1Id = UUID.randomUUID();
            UUID doc2Id = UUID.randomUUID();

            DocumentUploadResponseDto dto1 = DocumentUploadResponseDto.builder()
                    .id(doc1Id)
                    .documentId("doc-id-1")
                    .fileName("template1.csv")
                    .originalFilename("Template1.csv")
                    .documentType("Others")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .providerName("AWS_S3")
                    .serviceName("loan management")
                    .success(true)
                    .dateCreated(new Timestamp(System.currentTimeMillis()))
                    .build();

            DocumentUploadResponseDto dto2 = DocumentUploadResponseDto.builder()
                    .id(doc2Id)
                    .documentId("doc-id-2")
                    .fileName("template2.csv")
                    .originalFilename("Template2.csv")
                    .documentType("Others")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .providerName("AWS_S3")
                    .serviceName("loan management")
                    .success(true)
                    .dateCreated(new Timestamp(System.currentTimeMillis()))
                    .build();

            List<DocumentUploadResponseDto> dtoList = Arrays.asList(dto1, dto2);
            Page<DocumentUploadResponseDto> expectedPage = new PageImpl<>(dtoList);

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(expectedPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            "doc-id-1",
                            "template",
                            "Template",
                            "Others",
                            "BULK_LOAN_TEMPLATE",
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());
            assertEquals(2, response.getBody().getData().getContent().size());

            verify(documentUploadService).searchDocuments(any(DocumentSearchRequest.class));
        }

        @Test
        @DisplayName("Should successfully search documents with uploadType only")
        void searchDocuments_WithUploadTypeOnly() {
            DocumentUploadResponseDto dto = DocumentUploadResponseDto.builder()
                    .id(UUID.randomUUID())
                    .documentId("doc-id")
                    .uploadType("BULK_LOAN_TEMPLATE")
                    .success(true)
                    .build();

            Page<DocumentUploadResponseDto> expectedPage = new PageImpl<>(Collections.singletonList(dto));

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(expectedPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            null,
                            null,
                            null,
                            null,
                            "BULK_LOAN_TEMPLATE",
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(1, response.getBody().getData().getContent().size());
        }

        @Test
        @DisplayName("Should successfully search documents with documentType only")
        void searchDocuments_WithDocumentTypeOnly() {
            DocumentUploadResponseDto dto = DocumentUploadResponseDto.builder()
                    .id(UUID.randomUUID())
                    .documentId("doc-id")
                    .documentType("PDF")
                    .success(true)
                    .build();

            Page<DocumentUploadResponseDto> expectedPage = new PageImpl<>(Collections.singletonList(dto));

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(expectedPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            null,
                            null,
                            null,
                            "PDF",
                            null,
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(1, response.getBody().getData().getContent().size());
            assertEquals("PDF", response.getBody().getData().getContent().get(0).getDocumentType());
        }

        @Test
        @DisplayName("Should successfully search documents with fileName only")
        void searchDocuments_WithFileNameOnly() {
            DocumentUploadResponseDto dto = DocumentUploadResponseDto.builder()
                    .id(UUID.randomUUID())
                    .documentId("doc-id")
                    .fileName("template.csv")
                    .success(true)
                    .build();

            Page<DocumentUploadResponseDto> expectedPage = new PageImpl<>(Collections.singletonList(dto));

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(expectedPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            null,
                            "template",
                            null,
                            null,
                            null,
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(1, response.getBody().getData().getContent().size());
        }

        @Test
        @DisplayName("Should return empty page when no documents match")
        void searchDocuments_NoResults() {
            Page<DocumentUploadResponseDto> emptyPage = new PageImpl<>(Collections.emptyList());

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(emptyPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            null,
                            null,
                            null,
                            null,
                            "NON_EXISTENT_TYPE",
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(0, response.getBody().getData().getContent().size());
            assertEquals(0, response.getBody().getData().getTotalElements());
        }

        @Test
        @DisplayName("Should handle pagination correctly")
        void searchDocuments_WithPagination() {
            List<DocumentUploadResponseDto> dtoList = Arrays.asList(
                    DocumentUploadResponseDto.builder().id(UUID.randomUUID()).documentId("doc-1").build(),
                    DocumentUploadResponseDto.builder().id(UUID.randomUUID()).documentId("doc-2").build()
            );
            Page<DocumentUploadResponseDto> expectedPage = new PageImpl<>(dtoList);

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(expectedPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            null,
                            null,
                            null,
                            null,
                            "BULK_LOAN_TEMPLATE",
                            1,
                            10,
                            "dateCreated",
                            "ASC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(2, response.getBody().getData().getContent().size());
        }

        @Test
        @DisplayName("Should handle different sort directions")
        void searchDocuments_WithDifferentSortDirections() {
            DocumentUploadResponseDto dto = DocumentUploadResponseDto.builder()
                    .id(UUID.randomUUID())
                    .documentId("doc-id")
                    .build();

            Page<DocumentUploadResponseDto> expectedPage = new PageImpl<>(Collections.singletonList(dto));

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(expectedPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            null,
                            null,
                            null,
                            null,
                            null,
                            0,
                            20,
                            "fileName",
                            "ASC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            verify(documentUploadService).searchDocuments(any(DocumentSearchRequest.class));
        }

        @Test
        @DisplayName("Should throw BadRequestException when service fails")
        void searchDocuments_ServiceFailure() {
            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenThrow(new RuntimeException("Database error"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.searchDocuments(
                            null,
                            null,
                            null,
                            null,
                            "BULK_LOAN_TEMPLATE",
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    ));

            assertTrue(thrown.getMessage().contains("Error searching documents"));
        }

        @Test
        @DisplayName("Should propagate BadRequestException from service")
        void searchDocuments_ServiceBadRequest() {
            BadRequestException exception = new BadRequestException("Invalid search criteria");
            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenThrow(exception);

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> documentUploadController.searchDocuments(
                            null,
                            null,
                            null,
                            null,
                            null,
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    ));

            assertEquals("Invalid search criteria", thrown.getMessage());
        }

        @Test
        @DisplayName("Should return correct response status")
        void searchDocuments_CorrectResponseStatus() {
            Page<DocumentUploadResponseDto> emptyPage = new PageImpl<>(Collections.emptyList());

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(emptyPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            null,
                            null,
                            null,
                            null,
                            null,
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    );

            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }

        @Test
        @DisplayName("Should search by documentId")
        void searchDocuments_ByDocumentId() {
            DocumentUploadResponseDto dto = DocumentUploadResponseDto.builder()
                    .id(UUID.randomUUID())
                    .documentId("specific-doc-id")
                    .fileName("document.pdf")
                    .build();

            Page<DocumentUploadResponseDto> expectedPage = new PageImpl<>(Collections.singletonList(dto));

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(expectedPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            "specific-doc-id",
                            null,
                            null,
                            null,
                            null,
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(1, response.getBody().getData().getContent().size());
            assertEquals("specific-doc-id", response.getBody().getData().getContent().get(0).getDocumentId());
        }

        @Test
        @DisplayName("Should search by originalFilename")
        void searchDocuments_ByOriginalFilename() {
            DocumentUploadResponseDto dto = DocumentUploadResponseDto.builder()
                    .id(UUID.randomUUID())
                    .documentId("doc-id")
                    .originalFilename("MyOriginalFile.xlsx")
                    .build();

            Page<DocumentUploadResponseDto> expectedPage = new PageImpl<>(Collections.singletonList(dto));

            when(documentUploadService.searchDocuments(any(DocumentSearchRequest.class)))
                    .thenReturn(expectedPage);

            ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> response =
                    documentUploadController.searchDocuments(
                            null,
                            null,
                            "MyOriginalFile",
                            null,
                            null,
                            0,
                            20,
                            "dateCreated",
                            "DESC"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(1, response.getBody().getData().getContent().size());
        }
    }
}
