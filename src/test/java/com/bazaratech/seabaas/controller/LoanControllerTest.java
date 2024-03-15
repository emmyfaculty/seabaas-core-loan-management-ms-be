package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;
import com.bazaratech.seabaas.services.LoanService;
import com.bazaratech.seabaas.client.AuthTokenValidatorService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@WebMvcTest(LoanController.class)
public class LoanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LoanService loanService;

    @MockBean
    private LoanRepaymentScheduleService loanRepaymentScheduleService;

    @MockBean
    private AuthTokenValidatorService authTokenValidatorService;

    @InjectMocks
    private LoanController loanController;

    ObjectMapper mapper = new ObjectMapper();
    @Test
    void testCreateLoan() {
        final String request = "{\n" +
                "  \"access\": \"string\",\n" +
                "  \"permission\": {\n" +
                "    \"roles\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"permissions\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"modules\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"tenant_admin\": true,\n" +
                "    \"user\": {\n" +
                "      \"id\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "      \"firstname\": \"string\",\n" +
                "      \"lastname\": \"string\",\n" +
                "      \"email\": \"string\",\n" +
                "      \"username\": \"string\",\n" +
                "      \"phone\": \"string\",\n" +
                "      \"image\": \"string\",\n" +
                "      \"verified\": true,\n" +
                "      \"is_active\": true\n" +
                "    }\n" +
                "  },\n" +
                "  \"loan\": {\n" +
                "    \"loanId\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"customerName\": \"string\",\n" +
                "    \"customerId\": \"string\",\n" +
                "    \"acctNo\": \"string\",\n" +
                "    \"bvn\": \"string\",\n" +
                "    \"loanPurpose\": \"string\",\n" +
                "    \"principal\": 9700,\n" +
                "    \"interestRate\": 5,\n" +
                "    \"tenorValue\": 4,\n" +
                "    \"tenorPeriod\": \"HOURS\",\n" +
                "    \"isMoratoriumReq\": true,\n" +
                "    \"moratoriumValue\": 0,\n" +
                "    \"moratoriumPeriod\": \"string\",\n" +
                "    \"moratoriumDuration\": \"string\",\n" +
                "    \"isGraceReq\": true,\n" +
                "    \"graceValue\": 0,\n" +
                "    \"gracePeriod\": \"string\",\n" +
                "    \"disburseMethod\": \"ON_APPROVAL\",\n" +
                "    \"disburseAcct\": \"string\",\n" +
                "    \"disburseDate\": \"2024-03-14T17:12:26.213Z\",\n" +
                "    \"otherAcctNo\": \"string\",\n" +
                "    \"isDisburseNotReq\": true,\n" +
                "    \"notificationChannel\": \"string\",\n" +
                "    \"repaymentChannel\": \"string\",\n" +
                "    \"repaymentSource\": \"string\",\n" +
                "    \"repaymentAcct\": \"string\",\n" +
                "    \"status\": \"string\",\n" +
                "    \"tenantId\": \"string\",\n" +
                "    \"equityContribution\": 0,\n" +
                "    \"repaymentFrequency\": \"DAILY\",\n" +
                "    \"repaymentFrequencyPeriod\": \"string\",\n" +
                "    \"repaymentFrequencyStartDate\": \"string\",\n" +
                "    \"repaymentFrequencyValue\": \"string\",\n" +
                "    \"repaymentPattern\": \"REDUCING_BALANCE\",\n" +
                "    \"disbursementAccountLedgerId\": \"string\",\n" +
                "    \"customerCategory\": \"string\",\n" +
                "    \"oldData\": \"string\",\n" +
                "    \"supportingDocument\": \"string\",\n" +
                "    \"currency\": \"NGN\",\n" +
                "    \"channel\": \"string\",\n" +
                "    \"disbursementAccountSource\": \"CUSTOMER_REPAYMENT_ACCOUNT\",\n" +
                "    \"interestAccrualOption\": \"ON_REQUEST_APPROVAL\",\n" +
                "    \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "    \"productType\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"notificationEnabled\": true\n" +
                "  }\n" +
                "}";

        LoanResponseBodyDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanResponseBodyDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanResponseBodyDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(RequestBodyWrapperDto.class))).thenReturn(responseBodyWrapperDto);


            // When/Then
            try {
                mockMvc.perform(post("/api/v1/loans")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header("accessToken", "token")
                                .param("userId", String.valueOf(UUID.randomUUID()))
                                .param("username", "Sakawa")
                                .content(request))
                        .andExpect(status().isOk());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Test
    void testSaveLoanDraft() {
        final String request = "{\n" +
                "  \"access\": \"string\",\n" +
                "  \"permission\": {\n" +
                "    \"roles\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"permissions\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"modules\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"tenant_admin\": true,\n" +
                "    \"user\": {\n" +
                "      \"id\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "      \"firstname\": \"string\",\n" +
                "      \"lastname\": \"string\",\n" +
                "      \"email\": \"string\",\n" +
                "      \"username\": \"string\",\n" +
                "      \"phone\": \"string\",\n" +
                "      \"image\": \"string\",\n" +
                "      \"verified\": true,\n" +
                "      \"is_active\": true\n" +
                "    }\n" +
                "  },\n" +
                "  \"loan\": {\n" +
                "    \"loanId\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"customerName\": \"string\",\n" +
                "    \"customerId\": \"string\",\n" +
                "    \"acctNo\": \"string\",\n" +
                "    \"bvn\": \"string\",\n" +
                "    \"loanPurpose\": \"string\",\n" +
                "    \"principal\": 9700,\n" +
                "    \"interestRate\": 5,\n" +
                "    \"tenorValue\": 4,\n" +
                "    \"tenorPeriod\": \"HOURS\",\n" +
                "    \"isMoratoriumReq\": true,\n" +
                "    \"moratoriumValue\": 0,\n" +
                "    \"moratoriumPeriod\": \"string\",\n" +
                "    \"moratoriumDuration\": \"string\",\n" +
                "    \"isGraceReq\": true,\n" +
                "    \"graceValue\": 0,\n" +
                "    \"gracePeriod\": \"string\",\n" +
                "    \"disburseMethod\": \"ON_APPROVAL\",\n" +
                "    \"disburseAcct\": \"string\",\n" +
                "    \"disburseDate\": \"2024-03-14T17:12:26.213Z\",\n" +
                "    \"otherAcctNo\": \"string\",\n" +
                "    \"isDisburseNotReq\": true,\n" +
                "    \"notificationChannel\": \"string\",\n" +
                "    \"repaymentChannel\": \"string\",\n" +
                "    \"repaymentSource\": \"string\",\n" +
                "    \"repaymentAcct\": \"string\",\n" +
                "    \"status\": \"string\",\n" +
                "    \"tenantId\": \"string\",\n" +
                "    \"equityContribution\": 0,\n" +
                "    \"repaymentFrequency\": \"DAILY\",\n" +
                "    \"repaymentFrequencyPeriod\": \"string\",\n" +
                "    \"repaymentFrequencyStartDate\": \"string\",\n" +
                "    \"repaymentFrequencyValue\": \"string\",\n" +
                "    \"repaymentPattern\": \"REDUCING_BALANCE\",\n" +
                "    \"disbursementAccountLedgerId\": \"string\",\n" +
                "    \"customerCategory\": \"string\",\n" +
                "    \"oldData\": \"string\",\n" +
                "    \"supportingDocument\": \"string\",\n" +
                "    \"currency\": \"NGN\",\n" +
                "    \"channel\": \"string\",\n" +
                "    \"disbursementAccountSource\": \"CUSTOMER_REPAYMENT_ACCOUNT\",\n" +
                "    \"interestAccrualOption\": \"ON_REQUEST_APPROVAL\",\n" +
                "    \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "    \"productType\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"notificationEnabled\": true\n" +
                "  }\n" +
                "}";

        LoanResponseBodyDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanResponseBodyDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanResponseBodyDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(RequestBodyWrapperDto.class))).thenReturn(responseBodyWrapperDto);


            // When/Then
            try {
                mockMvc.perform(post("/api/v1/loans/save-draft")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header("accessToken", "token")
                                .param("userId", String.valueOf(UUID.randomUUID()))
                                .param("username", "Sakawa")
                                .content(request))
                        .andExpect(status().isOk());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Test
    void testUpdateLoan() {
        final String request = "{\n" +
                "  \"access\": \"string\",\n" +
                "  \"permission\": {\n" +
                "    \"roles\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"permissions\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"modules\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"tenant_admin\": true,\n" +
                "    \"user\": {\n" +
                "      \"id\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "      \"firstname\": \"string\",\n" +
                "      \"lastname\": \"string\",\n" +
                "      \"email\": \"string\",\n" +
                "      \"username\": \"string\",\n" +
                "      \"phone\": \"string\",\n" +
                "      \"image\": \"string\",\n" +
                "      \"verified\": true,\n" +
                "      \"is_active\": true\n" +
                "    }\n" +
                "  },\n" +
                "  \"loan\": {\n" +
                "    \"loanId\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"customerName\": \"string\",\n" +
                "    \"customerId\": \"string\",\n" +
                "    \"acctNo\": \"string\",\n" +
                "    \"bvn\": \"string\",\n" +
                "    \"loanPurpose\": \"string\",\n" +
                "    \"principal\": 9700,\n" +
                "    \"interestRate\": 5,\n" +
                "    \"tenorValue\": 4,\n" +
                "    \"tenorPeriod\": \"HOURS\",\n" +
                "    \"isMoratoriumReq\": true,\n" +
                "    \"moratoriumValue\": 0,\n" +
                "    \"moratoriumPeriod\": \"string\",\n" +
                "    \"moratoriumDuration\": \"string\",\n" +
                "    \"isGraceReq\": true,\n" +
                "    \"graceValue\": 0,\n" +
                "    \"gracePeriod\": \"string\",\n" +
                "    \"disburseMethod\": \"ON_APPROVAL\",\n" +
                "    \"disburseAcct\": \"string\",\n" +
                "    \"disburseDate\": \"2024-03-14T17:12:26.213Z\",\n" +
                "    \"otherAcctNo\": \"string\",\n" +
                "    \"isDisburseNotReq\": true,\n" +
                "    \"notificationChannel\": \"string\",\n" +
                "    \"repaymentChannel\": \"string\",\n" +
                "    \"repaymentSource\": \"string\",\n" +
                "    \"repaymentAcct\": \"string\",\n" +
                "    \"status\": \"string\",\n" +
                "    \"tenantId\": \"string\",\n" +
                "    \"equityContribution\": 0,\n" +
                "    \"repaymentFrequency\": \"DAILY\",\n" +
                "    \"repaymentFrequencyPeriod\": \"string\",\n" +
                "    \"repaymentFrequencyStartDate\": \"string\",\n" +
                "    \"repaymentFrequencyValue\": \"string\",\n" +
                "    \"repaymentPattern\": \"REDUCING_BALANCE\",\n" +
                "    \"disbursementAccountLedgerId\": \"string\",\n" +
                "    \"customerCategory\": \"string\",\n" +
                "    \"oldData\": \"string\",\n" +
                "    \"supportingDocument\": \"string\",\n" +
                "    \"currency\": \"NGN\",\n" +
                "    \"channel\": \"string\",\n" +
                "    \"disbursementAccountSource\": \"CUSTOMER_REPAYMENT_ACCOUNT\",\n" +
                "    \"interestAccrualOption\": \"ON_REQUEST_APPROVAL\",\n" +
                "    \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "    \"productType\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"notificationEnabled\": true\n" +
                "  }\n" +
                "}";

        LoanResponseBodyDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanResponseBodyDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanResponseBodyDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(RequestBodyWrapperDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(put("/api/v1/loans/4a2bfb1b-b907-41c3-8fb7-bab22c3b050e")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header("accessToken", "token")
                                .param("userId", String.valueOf(UUID.randomUUID()))
                                .param("username", "Sakawa")
                                .content(request))
                        .andExpect(status().isOk());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Test
    void testApprovePendingLoans(){
        String request = "{\n" +
                "  \"access\": \"string\",\n" +
                "  \"permission\": {\n" +
                "    \"roles\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"permissions\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"modules\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"tenant_admin\": true,\n" +
                "    \"user\": {\n" +
                "      \"id\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "      \"firstname\": \"string\",\n" +
                "      \"lastname\": \"string\",\n" +
                "      \"email\": \"string\",\n" +
                "      \"username\": \"string\",\n" +
                "      \"phone\": \"string\",\n" +
                "      \"image\": \"string\",\n" +
                "      \"verified\": true,\n" +
                "      \"is_active\": true\n" +
                "    }\n" +
                "  },\n" +
                "  \"loan\": {\n" +
                "    \"loanId\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"customerName\": \"string\",\n" +
                "    \"customerId\": \"string\",\n" +
                "    \"acctNo\": \"string\",\n" +
                "    \"bvn\": \"string\",\n" +
                "    \"loanPurpose\": \"string\",\n" +
                "    \"principal\": 9700,\n" +
                "    \"interestRate\": 5,\n" +
                "    \"tenorValue\": 4,\n" +
                "    \"tenorPeriod\": \"HOURS\",\n" +
                "    \"isMoratoriumReq\": true,\n" +
                "    \"moratoriumValue\": 0,\n" +
                "    \"moratoriumPeriod\": \"string\",\n" +
                "    \"moratoriumDuration\": \"string\",\n" +
                "    \"isGraceReq\": true,\n" +
                "    \"graceValue\": 0,\n" +
                "    \"gracePeriod\": \"string\",\n" +
                "    \"disburseMethod\": \"ON_APPROVAL\",\n" +
                "    \"disburseAcct\": \"string\",\n" +
                "    \"disburseDate\": \"2024-03-14T17:12:26.213Z\",\n" +
                "    \"otherAcctNo\": \"string\",\n" +
                "    \"isDisburseNotReq\": true,\n" +
                "    \"notificationChannel\": \"string\",\n" +
                "    \"repaymentChannel\": \"string\",\n" +
                "    \"repaymentSource\": \"string\",\n" +
                "    \"repaymentAcct\": \"string\",\n" +
                "    \"status\": \"string\",\n" +
                "    \"tenantId\": \"string\",\n" +
                "    \"equityContribution\": 0,\n" +
                "    \"repaymentFrequency\": \"DAILY\",\n" +
                "    \"repaymentFrequencyPeriod\": \"string\",\n" +
                "    \"repaymentFrequencyStartDate\": \"string\",\n" +
                "    \"repaymentFrequencyValue\": \"string\",\n" +
                "    \"repaymentPattern\": \"REDUCING_BALANCE\",\n" +
                "    \"disbursementAccountLedgerId\": \"string\",\n" +
                "    \"customerCategory\": \"string\",\n" +
                "    \"oldData\": \"string\",\n" +
                "    \"supportingDocument\": \"string\",\n" +
                "    \"currency\": \"NGN\",\n" +
                "    \"channel\": \"string\",\n" +
                "    \"disbursementAccountSource\": \"CUSTOMER_REPAYMENT_ACCOUNT\",\n" +
                "    \"interestAccrualOption\": \"ON_REQUEST_APPROVAL\",\n" +
                "    \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "    \"productType\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"notificationEnabled\": true\n" +
                "  }\n" +
                "}";

        LoanResponseBodyDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanResponseBodyDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanResponseBodyDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(RequestBodyWrapperDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(post("/api/v1/loans/request-approval/c6247feb-9ba9-44ef-8563-a6b7ba316806")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header("accessToken", "token")
                                .param("userId", String.valueOf(UUID.randomUUID()))
                                .param("username", "Sakawa")
                                .content(request))
                        .andExpect(status().isOk());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

    }

    @Test
    void testRequestLoanApproval(){
        String request = "{\n" +
                "  \"access\": \"string\",\n" +
                "  \"permission\": {\n" +
                "    \"roles\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"permissions\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"modules\": [\n" +
                "      \"string\"\n" +
                "    ],\n" +
                "    \"tenant_admin\": true,\n" +
                "    \"user\": {\n" +
                "      \"id\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "      \"firstname\": \"string\",\n" +
                "      \"lastname\": \"string\",\n" +
                "      \"email\": \"string\",\n" +
                "      \"username\": \"string\",\n" +
                "      \"phone\": \"string\",\n" +
                "      \"image\": \"string\",\n" +
                "      \"verified\": true,\n" +
                "      \"is_active\": true\n" +
                "    }\n" +
                "  },\n" +
                "  \"loan\": {\n" +
                "    \"loanId\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"customerName\": \"string\",\n" +
                "    \"customerId\": \"string\",\n" +
                "    \"acctNo\": \"string\",\n" +
                "    \"bvn\": \"string\",\n" +
                "    \"loanPurpose\": \"string\",\n" +
                "    \"principal\": 9700,\n" +
                "    \"interestRate\": 5,\n" +
                "    \"tenorValue\": 4,\n" +
                "    \"tenorPeriod\": \"HOURS\",\n" +
                "    \"isMoratoriumReq\": true,\n" +
                "    \"moratoriumValue\": 0,\n" +
                "    \"moratoriumPeriod\": \"string\",\n" +
                "    \"moratoriumDuration\": \"string\",\n" +
                "    \"isGraceReq\": true,\n" +
                "    \"graceValue\": 0,\n" +
                "    \"gracePeriod\": \"string\",\n" +
                "    \"disburseMethod\": \"ON_APPROVAL\",\n" +
                "    \"disburseAcct\": \"string\",\n" +
                "    \"disburseDate\": \"2024-03-14T17:12:26.213Z\",\n" +
                "    \"otherAcctNo\": \"string\",\n" +
                "    \"isDisburseNotReq\": true,\n" +
                "    \"notificationChannel\": \"string\",\n" +
                "    \"repaymentChannel\": \"string\",\n" +
                "    \"repaymentSource\": \"string\",\n" +
                "    \"repaymentAcct\": \"string\",\n" +
                "    \"status\": \"string\",\n" +
                "    \"tenantId\": \"string\",\n" +
                "    \"equityContribution\": 0,\n" +
                "    \"repaymentFrequency\": \"DAILY\",\n" +
                "    \"repaymentFrequencyPeriod\": \"string\",\n" +
                "    \"repaymentFrequencyStartDate\": \"string\",\n" +
                "    \"repaymentFrequencyValue\": \"string\",\n" +
                "    \"repaymentPattern\": \"REDUCING_BALANCE\",\n" +
                "    \"disbursementAccountLedgerId\": \"string\",\n" +
                "    \"customerCategory\": \"string\",\n" +
                "    \"oldData\": \"string\",\n" +
                "    \"supportingDocument\": \"string\",\n" +
                "    \"currency\": \"NGN\",\n" +
                "    \"channel\": \"string\",\n" +
                "    \"disbursementAccountSource\": \"CUSTOMER_REPAYMENT_ACCOUNT\",\n" +
                "    \"interestAccrualOption\": \"ON_REQUEST_APPROVAL\",\n" +
                "    \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "    \"productType\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\",\n" +
                "    \"notificationEnabled\": true\n" +
                "  }\n" +
                "}";

        LoanResponseBodyDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanResponseBodyDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanResponseBodyDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(RequestBodyWrapperDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(post("/api/v1/loans/confirm-approval/b23a998a-ee14-4df2-a29b-268c0c08a3ae")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header("accessToken", "token")
                                .param("userId", String.valueOf(UUID.randomUUID()))
                                .param("username", "Sakawa")
                                .content(request))
                        .andExpect(status().isOk());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

    }

    @Test
    public void testGetAllPendingLoans() {
        // Mock the service response
            ResponseBodyWrapperDto<LoanResponseBodyDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), new LoanResponseBodyDto());
            when(loanService.createLoan(any(RequestBodyWrapperDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(get("/api/v1/loans/all/pending-loans")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header("accessToken", "token")
                                .param("userId", String.valueOf(UUID.randomUUID()))
                                .param("username", "Sakawa")
                        )
                        .andExpect(status().isOk());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
    }

    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

}
