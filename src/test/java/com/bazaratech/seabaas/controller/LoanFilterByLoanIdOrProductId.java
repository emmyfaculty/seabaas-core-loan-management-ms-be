package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.services.LoanService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class LoanFilterByLoanIdOrProductId {
    @Mock
    private LoanService loanService;

    @InjectMocks
    private LoanController loanController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MockMvc mockMvc;

    @Test
    public void testFilterLoansWithLoanId() throws Exception {
        UUID loanId = UUID.randomUUID();
        UUID productId = null;
        RequestBodyWrapperDto requestBodyWrapperDto = new RequestBodyWrapperDto();

        List<LoanDto> loanDtoList = Collections.singletonList(new LoanDto());

        // Mocking loanService.filterLoans() method
        when(loanService.filterLoans(loanId, productId, requestBodyWrapperDto)).thenReturn(new ResponseBodyWrapperDto<>(createResponseStatus(),loanDtoList));

        // Setting up mockMvc
        mockMvc = MockMvcBuilders.standaloneSetup(loanController).build();

        // Performing GET request
        MockHttpServletResponse response = mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/loans/filter")
                        .param("loanId", loanId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn()
                .getResponse();

        // Verifying response
        assert response.getStatus() == 200; // Check for HTTP 200 OK
    }

    @Test
    public void testFilterLoansWithProductId() throws Exception {
        UUID loanId = null;
        UUID productId = UUID.randomUUID();
        RequestBodyWrapperDto requestBodyWrapperDto = new RequestBodyWrapperDto();

        List<LoanDto> loanDtoList = Collections.singletonList(new LoanDto());

        // Mocking loanService.filterLoans() method
        when(loanService.filterLoans(loanId, productId, requestBodyWrapperDto)).thenReturn(new ResponseBodyWrapperDto<>(createResponseStatus(),loanDtoList));

        // Setting up mockMvc
        mockMvc = MockMvcBuilders.standaloneSetup(loanController).build();

        // Performing GET request
        MockHttpServletResponse response = mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/loans/filter")
                        .param("productId", productId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn()
                .getResponse();

        // Verifying response
        assert response.getStatus() == 200; // Check for HTTP 200 OK
        assert response.getContentAsString() != null; // Check if response is not empty
    }

    @Test
    public void testFilterLoansWithoutParameters() throws Exception {
        // Setting up mockMvc
        mockMvc = MockMvcBuilders.standaloneSetup(loanController).build();

        // Performing GET request without parameters
        MockHttpServletResponse response = mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/loans/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn()
                .getResponse();

        // Verifying response
        assert response.getStatus() == 400; // Check for HTTP 400 Bad Request
    }

    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

}
