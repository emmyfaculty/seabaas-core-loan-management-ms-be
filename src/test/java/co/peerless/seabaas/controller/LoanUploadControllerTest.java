package co.peerless.seabaas.controller;

import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.services.LoanUploadService;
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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanUploadControllerTest {

    @Mock
    private LoanUploadService loanUploadService;

    @InjectMocks
    private LoanUploadController loanUploadController;

    private MultipartFile mockFile;

    @BeforeEach
    void setUp() {
        mockFile = new MockMultipartFile(
                "file",
                "loans.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "test content".getBytes()
        );
    }

    @Nested
    @DisplayName("Upload File Endpoint Tests")
    class UploadFileTests {

        @Test
        @DisplayName("Should successfully upload and process loan file")
        void uploadFile_Success() {
            List<LoanUploadModel> loanRequests = createMockLoanUploadModels(5);
            when(loanUploadService.processFileAsync(any(MultipartFile.class))).thenReturn(loanRequests);
            doNothing().when(loanUploadService).processLoanRequests(loanRequests);

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.uploadFile(mockFile);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            LoanUploadResponse data = response.getBody().getData();
            assertEquals(5, data.getTotalCount());
            assertEquals(5, data.getSuccessCount());
            assertEquals(0, data.getFailedCount());
            assertTrue(data.getMessage().contains("processing 5 loan upload requests"));
            assertTrue(data.getFailedRecords().isEmpty());

            verify(loanUploadService).processFileAsync(mockFile);
            verify(loanUploadService).processLoanRequests(loanRequests);
        }

        @Test
        @DisplayName("Should throw BadRequestException when validation fails")
        void uploadFile_BadRequest() {
            BadRequestException exception = new BadRequestException("Invalid file format");
            when(loanUploadService.processFileAsync(any(MultipartFile.class))).thenThrow(exception);

            assertThrows(BadRequestException.class, () -> loanUploadController.uploadFile(mockFile));

            verify(loanUploadService).processFileAsync(mockFile);
            verify(loanUploadService, never()).processLoanRequests(any());
        }

        @Test
        @DisplayName("Should throw ExcelProcessingException for general errors")
        void uploadFile_ExcelProcessingError() {
            when(loanUploadService.processFileAsync(any(MultipartFile.class)))
                    .thenThrow(new RuntimeException("Unexpected error"));

            ExcelProcessingException thrown = assertThrows(ExcelProcessingException.class,
                    () -> loanUploadController.uploadFile(mockFile));

            assertTrue(thrown.getMessage().contains("Error processing Excel file"));
            verify(loanUploadService).processFileAsync(mockFile);
        }

        @Test
        @DisplayName("Should handle empty loan list")
        void uploadFile_EmptyList() {
            List<LoanUploadModel> emptyList = new ArrayList<>();
            when(loanUploadService.processFileAsync(any(MultipartFile.class))).thenReturn(emptyList);
            doNothing().when(loanUploadService).processLoanRequests(emptyList);

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.uploadFile(mockFile);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            LoanUploadResponse data = response.getBody().getData();
            assertEquals(0, data.getTotalCount());
            assertEquals(0, data.getSuccessCount());
            assertEquals(0, data.getFailedCount());
            assertTrue(data.getFailedRecords().isEmpty());
        }

        @Test
        @DisplayName("Should handle single loan upload")
        void uploadFile_SingleLoan() {
            List<LoanUploadModel> loanRequests = createMockLoanUploadModels(1);
            when(loanUploadService.processFileAsync(any(MultipartFile.class))).thenReturn(loanRequests);
            doNothing().when(loanUploadService).processLoanRequests(loanRequests);

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.uploadFile(mockFile);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            LoanUploadResponse data = response.getBody().getData();
            assertEquals(1, data.getTotalCount());
            assertEquals(1, data.getSuccessCount());
            assertTrue(data.getMessage().contains("processing 1 loan upload requests"));
        }
    }

    @Nested
    @DisplayName("Response Status Tests")
    class ResponseStatusTests {

        @Test
        @DisplayName("Should return correct response status in upload response")
        void responseStatus_InUploadResponse() {
            List<LoanUploadModel> loanRequests = createMockLoanUploadModels(1);
            when(loanUploadService.processFileAsync(any(MultipartFile.class))).thenReturn(loanRequests);
            doNothing().when(loanUploadService).processLoanRequests(loanRequests);

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.uploadFile(mockFile);

            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }
    }

    private List<LoanUploadModel> createMockLoanUploadModels(int count) {
        List<LoanUploadModel> models = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            models.add(createMockLoanUploadModel("SUCCESS"));
        }
        return models;
    }

    private LoanUploadModel createMockLoanUploadModel(String validationStatus) {
        LoanUploadModel model = new LoanUploadModel();
        model.setId(UUID.randomUUID());
        model.setAcctNo("ACC" + UUID.randomUUID().toString().substring(0, 8));
        model.setValidationStatus(validationStatus);
        model.setPrincipal(10000.0);
        model.setInterestRate(5.5);
        model.setTenorValue(12);
        model.setTenorPeriod("MONTHS");
        return model;
    }
}
