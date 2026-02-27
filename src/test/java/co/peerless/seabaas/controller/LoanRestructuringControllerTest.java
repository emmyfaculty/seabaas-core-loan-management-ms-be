package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.dto.request.LoanCheckerRequestDto;
import co.peerless.seabaas.dto.request.LoanRestructureRequestDto;
import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.LoanRestructureHistoryResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.dto.response.RestructuringLoanResponseDto;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.LoanRestructuringException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.services.LoanRestructuringService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;

import java.beans.PropertyEditor;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanRestructuringControllerTest {

    @Mock
    private LoanRestructuringService loanRestructuringService;

    @Mock
    private RetrieveUserDetailsService retrieveUserDetailsService;

    @Mock
    private HttpServletRequest httpServletRequest;

    @InjectMocks
    private LoanRestructuringController controller;

    @Test
    void initBinder_registersUuidEditor() {
        WebDataBinder binder = mock(WebDataBinder.class);

        controller.initBinder(binder);

        verify(binder).registerCustomEditor(eq(UUID.class), any(PropertyEditor.class));
    }

    @Test
    void requestLoanRestructuring_returnsOkWithServiceResponse() {
        LoanRestructureRequestDto request = new LoanRestructureRequestDto();
        ResponseBodyWrapperDto<LoanResponseBodyDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), new LoanResponseBodyDto());
        when(loanRestructuringService.requestLoanRestructuring(request)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> response =
                controller.requestLoanRestructuring(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(serviceResponse, response.getBody());
        verify(loanRestructuringService).requestLoanRestructuring(request);
    }

    @Test
    void fetchLoanRestructuringHistoryByLoanId_returnsOkWithServiceResponse() {
        UUID loanId = UUID.randomUUID();
        ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), List.of(new LoanRestructureHistoryResponseDto()));
        when(loanRestructuringService.fetchLoanRestructuringByLoanId(loanId)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>>> response =
                controller.fetchLoanRestructuringHistoryByLoanId(loanId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(serviceResponse, response.getBody());
        verify(loanRestructuringService).fetchLoanRestructuringByLoanId(loanId);
    }

    @Test
    void fetchLoanRestructuringHistoryByRequestId_returnsOkWithServiceResponse() {
        UUID requestId = UUID.randomUUID();
        ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), List.of(new LoanRestructureHistoryResponseDto()));
        when(loanRestructuringService.fetchLoanRestructuringByRequestId(requestId)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>>> response =
                controller.fetchLoanRestructuringHistoryByRequestId(requestId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(serviceResponse, response.getBody());
        verify(loanRestructuringService).fetchLoanRestructuringByRequestId(requestId);
    }

    @Test
    void getLoanByLoanId_returnsServiceResponse() {
        UUID loanId = UUID.randomUUID();
        ResponseBodyWrapperDto<RestructuringLoanResponseDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), new RestructuringLoanResponseDto());
        when(loanRestructuringService.retrieveLoanByLoanId(loanId)).thenReturn(serviceResponse);

        ResponseBodyWrapperDto<RestructuringLoanResponseDto> response = controller.getLoanByLoanId(loanId);

        assertEquals(serviceResponse, response);
        verify(loanRestructuringService).retrieveLoanByLoanId(loanId);
    }

    @Test
    void confirmAction_returnsOkWithServiceResponse() {
        LoanCheckerRequestDto request = new LoanCheckerRequestDto();
        ResponseBodyWrapperDto<LoanResponseBodyDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), new LoanResponseBodyDto());
        when(loanRestructuringService.reviewLoanRestructuring(request, false)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> response = controller.confirmAction(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(serviceResponse, response.getBody());
        verify(loanRestructuringService).reviewLoanRestructuring(request, false);
    }

    @Test
    void requestApproval_returnsOkWithServiceResponse() {
        UUID requestId = UUID.randomUUID();
        ResponseBodyWrapperDto<LoanResponseBodyDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), new LoanResponseBodyDto());
        when(loanRestructuringService.requestLoanRestructureReview(requestId)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> response = controller.requestApproval(requestId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(serviceResponse, response.getBody());
        verify(loanRestructuringService).requestLoanRestructureReview(requestId);
    }

    // -------------------------------------------------------------------------
    // Additional positive tests
    // -------------------------------------------------------------------------

    @Test
    void requestLoanRestructuring_responseBodyIsNotNull() {
        LoanRestructureRequestDto request = new LoanRestructureRequestDto();
        ResponseBodyWrapperDto<LoanResponseBodyDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), new LoanResponseBodyDto());
        when(loanRestructuringService.requestLoanRestructuring(request)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> response =
                controller.requestLoanRestructuring(request);

        assertNotNull(response.getBody());
        assertNotNull(response.getBody().getStatus());
        assertEquals("0", response.getBody().getStatus().getStatusCode());
    }

    @Test
    void fetchLoanRestructuringHistoryByLoanId_returnsEmptyList() {
        UUID loanId = UUID.randomUUID();
        ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), Collections.emptyList());
        when(loanRestructuringService.fetchLoanRestructuringByLoanId(loanId)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>>> response =
                controller.fetchLoanRestructuringHistoryByLoanId(loanId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(0, response.getBody().getData().size());
    }

    @Test
    void fetchLoanRestructuringHistoryByRequestId_returnsEmptyListWhenNoneFound() {
        UUID requestId = UUID.randomUUID();
        ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), Collections.emptyList());
        when(loanRestructuringService.fetchLoanRestructuringByRequestId(requestId)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>>> response =
                controller.fetchLoanRestructuringHistoryByRequestId(requestId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(0, response.getBody().getData().size());
    }

    @Test
    void getLoanByLoanId_responseDataIsNotNull() {
        UUID loanId = UUID.randomUUID();
        RestructuringLoanResponseDto dto = new RestructuringLoanResponseDto();
        ResponseBodyWrapperDto<RestructuringLoanResponseDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), dto);
        when(loanRestructuringService.retrieveLoanByLoanId(loanId)).thenReturn(serviceResponse);

        ResponseBodyWrapperDto<RestructuringLoanResponseDto> response = controller.getLoanByLoanId(loanId);

        assertNotNull(response);
        assertNotNull(response.getData());
        assertEquals(dto, response.getData());
    }

    @Test
    void confirmAction_withApprovedStatus_returnsOk() {
        LoanCheckerRequestDto request = new LoanCheckerRequestDto();
        request.setApprovalStatus(LoanActivityState.APPROVED);
        request.setRequestId(UUID.randomUUID());
        ResponseBodyWrapperDto<LoanResponseBodyDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), new LoanResponseBodyDto());
        when(loanRestructuringService.reviewLoanRestructuring(request, false)).thenReturn(serviceResponse);

        ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> response = controller.confirmAction(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(serviceResponse, response.getBody());
    }

    @Test
    void requestApproval_passesCorrectRequestIdToService() {
        UUID requestId = UUID.randomUUID();
        ResponseBodyWrapperDto<LoanResponseBodyDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), new LoanResponseBodyDto());
        when(loanRestructuringService.requestLoanRestructureReview(requestId)).thenReturn(serviceResponse);

        controller.requestApproval(requestId);

        verify(loanRestructuringService).requestLoanRestructureReview(requestId);
    }

    @Test
    void getLoanByLoanId_withNullData_returnsWrapperWithNullData() {
        UUID loanId = UUID.randomUUID();
        ResponseBodyWrapperDto<RestructuringLoanResponseDto> serviceResponse =
                new ResponseBodyWrapperDto<>(successStatus(), null);
        when(loanRestructuringService.retrieveLoanByLoanId(loanId)).thenReturn(serviceResponse);

        ResponseBodyWrapperDto<RestructuringLoanResponseDto> response = controller.getLoanByLoanId(loanId);

        assertNotNull(response);
        assertNull(response.getData());
    }


    @Test
    void requestLoanRestructuring_whenServiceThrowsLoanRestructuringException_propagatesException() {
        LoanRestructureRequestDto request = new LoanRestructureRequestDto();
        when(loanRestructuringService.requestLoanRestructuring(request))
                .thenThrow(new LoanRestructuringException("Pending restructure exists", HttpStatus.BAD_REQUEST));

        assertThrows(LoanRestructuringException.class, () -> controller.requestLoanRestructuring(request));
        verify(loanRestructuringService).requestLoanRestructuring(request);
    }

    @Test
    void requestLoanRestructuring_whenServiceThrowsBadRequestException_propagatesException() {
        LoanRestructureRequestDto request = new LoanRestructureRequestDto();
        when(loanRestructuringService.requestLoanRestructuring(request))
                .thenThrow(new BadRequestException("New principal must be >= outstanding balance"));

        assertThrows(BadRequestException.class, () -> controller.requestLoanRestructuring(request));
    }

    @Test
    void fetchLoanRestructuringHistoryByLoanId_whenServiceThrowsException_propagatesException() {
        UUID loanId = UUID.randomUUID();
        when(loanRestructuringService.fetchLoanRestructuringByLoanId(loanId))
                .thenThrow(new RuntimeException("Unexpected DB error"));

        assertThrows(RuntimeException.class, () -> controller.fetchLoanRestructuringHistoryByLoanId(loanId));
        verify(loanRestructuringService).fetchLoanRestructuringByLoanId(loanId);
    }

    @Test
    void fetchLoanRestructuringHistoryByRequestId_whenServiceThrowsException_propagatesException() {
        UUID requestId = UUID.randomUUID();
        when(loanRestructuringService.fetchLoanRestructuringByRequestId(requestId))
                .thenThrow(new RuntimeException("Unexpected DB error"));

        assertThrows(RuntimeException.class, () -> controller.fetchLoanRestructuringHistoryByRequestId(requestId));
        verify(loanRestructuringService).fetchLoanRestructuringByRequestId(requestId);
    }

    @Test
    void getLoanByLoanId_whenLoanNotFound_propagatesLoanRestructuringException() {
        UUID loanId = UUID.randomUUID();
        when(loanRestructuringService.retrieveLoanByLoanId(loanId))
                .thenThrow(new LoanRestructuringException(
                        "Loan with loan id: " + loanId + " does not exist", HttpStatus.BAD_REQUEST));

        assertThrows(LoanRestructuringException.class, () -> controller.getLoanByLoanId(loanId));
        verify(loanRestructuringService).retrieveLoanByLoanId(loanId);
    }

    @Test
    void confirmAction_whenNoPendingApprovalFound_propagatesLoanRestructuringException() {
        LoanCheckerRequestDto request = new LoanCheckerRequestDto();
        request.setApprovalStatus(LoanActivityState.APPROVED);
        request.setRequestId(UUID.randomUUID());
        when(loanRestructuringService.reviewLoanRestructuring(request, false))
                .thenThrow(new LoanRestructuringException(
                        "Loan cannot be restructured, No pending approval found", HttpStatus.BAD_REQUEST));

        assertThrows(LoanRestructuringException.class, () -> controller.confirmAction(request));
        verify(loanRestructuringService).reviewLoanRestructuring(request, false);
    }

    @Test
    void confirmAction_whenRequestNotFound_propagatesNotFoundException() {
        LoanCheckerRequestDto request = new LoanCheckerRequestDto();
        request.setApprovalStatus(LoanActivityState.APPROVED);
        request.setRequestId(UUID.randomUUID());
        when(loanRestructuringService.reviewLoanRestructuring(request, false))
                .thenThrow(new NotFoundException("There is no Pending restructure request for request id"));

        assertThrows(NotFoundException.class, () -> controller.confirmAction(request));
    }

    @Test
    void requestApproval_whenRequestNotFoundInInitiatedState_propagatesNotFoundException() {
        UUID requestId = UUID.randomUUID();
        when(loanRestructuringService.requestLoanRestructureReview(requestId))
                .thenThrow(new NotFoundException(
                        "There is no loan restructure request in INITIATED mode for request id: " + requestId));

        assertThrows(NotFoundException.class, () -> controller.requestApproval(requestId));
        verify(loanRestructuringService).requestLoanRestructureReview(requestId);
    }

    @Test
    void requestApproval_whenUnexpectedErrorOccurs_propagatesLoanRestructuringException() {
        UUID requestId = UUID.randomUUID();
        when(loanRestructuringService.requestLoanRestructureReview(requestId))
                .thenThrow(new LoanRestructuringException(
                        "An unexpected error occurred", HttpStatus.INTERNAL_SERVER_ERROR));

        assertThrows(LoanRestructuringException.class, () -> controller.requestApproval(requestId));
    }

    private ResponseStatusDto successStatus() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusCode("0");
        status.setStatusDesc("Success");
        return status;
    }
}
