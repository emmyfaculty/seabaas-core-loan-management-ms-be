package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.services.BulkLoanLiquidationService;
import co.peerless.seabaas.services.LoanLiquidationService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanLiquidationControllerTest {

    @Mock
    private LoanLiquidationService loanLiquidationService;

    @Mock
    private BulkLoanLiquidationService bulkLoanLiquidationService;

    @Mock
    private RetrieveUserDetailsService retrieveUserDetailsService;

    @Mock
    private HttpServletRequest httpServletRequest;

    @InjectMocks
    private LoanLiquidationController loanLiquidationController;

    @Test
    @DisplayName("Should successfully bulk upload liquidation file")
    void bulkLiquidationUploadFile_Success() {
        MultipartFile mockFile = new MockMultipartFile(
                "file",
                "liquidation.csv",
                "text/csv",
                "test content".getBytes()
        );

        List<LoanLiquidationRequestUploadModel> requests = new ArrayList<>();

        LoanLiquidationRequestUploadModel success = new LoanLiquidationRequestUploadModel();
        success.setBatchId("liq-batch-001");
        success.setLoanAccount("LM0001");
        success.setStatus(LoanStatus.VALIDATED);
        success.setStatusDescription("Validation successful");
        requests.add(success);

        LoanLiquidationRequestUploadModel failed = new LoanLiquidationRequestUploadModel();
        failed.setBatchId("liq-batch-001");
        failed.setLoanAccount("LM0002");
        failed.setCustomerId("cust-002");
        failed.setStatus(LoanStatus.FAILED);
        failed.setStatusDescription("liquidation amount not equal to total outstanding amount");
        requests.add(failed);

        when(bulkLoanLiquidationService.processBulkLiquidationUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL))
                .thenReturn(requests);

        ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                loanLiquidationController.bulkLiquidationUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        LoanUploadResponse data = response.getBody().getData();
        assertEquals("liq-batch-001", data.getBatchId());
        assertEquals(2, data.getTotalCount());
        assertEquals(1, data.getSuccessCount());
        assertEquals(1, data.getFailedCount());
        assertEquals(1, data.getFailedRecords().size());
        assertEquals("LM0002", data.getFailedRecords().get(0).getAccountNumber());

        verify(bulkLoanLiquidationService).processBulkLiquidationUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);
    }

    @Test
    @DisplayName("Should propagate bad request exception for bulk liquidation upload")
    void bulkLiquidationUploadFile_BadRequest() {
        MultipartFile mockFile = new MockMultipartFile(
                "file",
                "liquidation.csv",
                "text/csv",
                "test content".getBytes()
        );

        when(bulkLoanLiquidationService.processBulkLiquidationUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL))
                .thenThrow(new BadRequestException("Missing required headers"));

        assertThrows(BadRequestException.class,
                () -> loanLiquidationController.bulkLiquidationUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL));
    }

    @Test
    @DisplayName("Should wrap unexpected errors for bulk liquidation upload")
    void bulkLiquidationUploadFile_UnexpectedError() {
        MultipartFile mockFile = new MockMultipartFile(
                "file",
                "liquidation.csv",
                "text/csv",
                "test content".getBytes()
        );

        when(bulkLoanLiquidationService.processBulkLiquidationUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL))
                .thenThrow(new RuntimeException("Unexpected failure"));

        ExcelProcessingException thrown = assertThrows(ExcelProcessingException.class,
                () -> loanLiquidationController.bulkLiquidationUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL));

        assertTrue(thrown.getMessage().contains("Error processing bulk liquidation file"));
    }
}
