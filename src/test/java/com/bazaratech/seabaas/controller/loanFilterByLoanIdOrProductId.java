package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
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
public class loanFilterByLoanIdOrProductId {
    @Mock
    private LoanService loanService;

    @InjectMocks
    private LoanController loanController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MockMvc mockMvc;

    @Test
    public void testFilterLoansWithLoanId() throws Exception {
        UUID loanId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String username = "Sakawa";

        RequestBodyWrapperDto request = new RequestBodyWrapperDto();
        LoanResponseBodyDto loanBody = new LoanResponseBodyDto();
        loanBody.setLoanId(loanId);

        loanBody.getLoan().setProductId(productId);

        UserDto user = new UserDto();
        user.setUsername(username);
        user.setId(userId);

        PermissionDto permissionDto = new PermissionDto();
        permissionDto.setUser(user);

        request.setLoan(loanBody.getLoan());
        request.setPermission(permissionDto);
        List<LoanResponseBodyDto> loanDtoList = Collections.singletonList(new LoanResponseBodyDto());

        // Mocking loanService.filterLoans() method
        when(loanService.filterLoans(loanId, productId, request)).thenReturn(new ResponseBodyWrapperDto<>(createResponseStatus(),loanDtoList));

        // Setting up mockMvc
        mockMvc = MockMvcBuilders.standaloneSetup(loanController).build();

        // Performing GET request
        MockHttpServletResponse response = mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/loans/filter")

                        .contentType(MediaType.APPLICATION_JSON)
                        .header("accessToken", "token")
                        .param("loanId", loanId.toString())
                        .param("userId", String.valueOf(UUID.randomUUID()))
                        .param("username", "Sakawa")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn()
                .getResponse();

        // Verifying response
        assert response.getStatus() == 200; // Check for HTTP 200 OK
    }

    @Test
    public void testFilterLoansWithProductId() throws Exception {
        UUID loanId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String username = "Sakawa";

        RequestBodyWrapperDto request = new RequestBodyWrapperDto();
        LoanResponseBodyDto responseDto = new LoanResponseBodyDto();
        responseDto.setLoanId(loanId);
        responseDto.getLoan().setProductId(productId);
        UserDto user = new UserDto();
        user.setUsername(username);
        user.setId(userId);

        PermissionDto permissionDto = new PermissionDto();
        permissionDto.setUser(user);
        request.setLoan(request.getLoan());
        request.setPermission(permissionDto);

        List<LoanResponseBodyDto> loanDtoList = Collections.singletonList(new LoanResponseBodyDto());

        // Mocking loanService.filterLoans() method
        when(loanService.filterLoans(loanId, productId, request)).thenReturn(new ResponseBodyWrapperDto<>(createResponseStatus(),loanDtoList));

        // Setting up mockMvc
        mockMvc = MockMvcBuilders.standaloneSetup(loanController).build();

        // Performing GET request
        MockHttpServletResponse response = mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/loans/filter/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("accessToken", "token")
                        .param("userId", String.valueOf(UUID.randomUUID()))
                        .param("username","Sakawa")
                        .param("productId",String.valueOf(UUID.randomUUID()))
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
                        .header("accessToken", "token")
                        .param("userId", String.valueOf(UUID.randomUUID()))
                        .param("username", "Sakawa")
                        .param("loanId", "")
                        .param("productId", "")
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
