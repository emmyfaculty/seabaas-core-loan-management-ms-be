package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.InstallmentFrequencyDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;
import com.bazaratech.seabaas.services.LoanService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LoanController.class)
public class LoanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LoanService loanService;

    @MockBean
    private LoanRepaymentScheduleService loanRepaymentScheduleService;

    @InjectMocks
    private LoanController loanController;

    ObjectMapper mapper = new ObjectMapper();
    @Test
    void testCreateLoan() {
        final String request = "{\n" +
                "  \"customerName\": \"John Doe\",\n" +
                "  \"customerId\": \"CUST123\",\n" +
                "  \"acctNo\": \"ACC123456\",\n" +
                "  \"bvn\": \"123456789\",\n" +
                "  \"loanPurpose\": \"Home Improvement\",\n" +
                "  \"principal\": 50000.00,\n" +
                "  \"interestRate\": 6,\n" +
                "  \"tenorValue\": 12,\n" +
                "  \"tenorPeriod\": \"MONTHS\",\n" +
                "  \"isMoratoriumReq\": true,\n" +
                "  \"currency\":\"NGN\",\n" +
                "  \"moratoriumValue\": 3,\n" +
                "  \"moratoriumPeriod\": \"Months\",\n" +
                "  \"moratoriumDuration\": \"Fixed\",\n" +
                "  \"isGraceReq\": true,\n" +
                "  \"graceValue\": 1,\n" +
                "  \"gracePeriod\": \"Months\",\n" +
                "  \"disburseMethd\": \"7a687ce7-e1b3-44ac-b15c-352b75549a8c\",\n" +
                "  \"disburseAcct\": \"ACC789012\",\n" +
                "  \"disburseDate\": \"2024-03-06\",\n" +
                "  \"otherAcctNo\": \"ACC789456\",\n" +
                "  \"isDisburseNotReq\": false,\n" +
                "  \"notificationChannel\": \"Email\",\n" +
                "  \"repaymentChannel\": \"Bank Transfer\",\n" +
                "  \"repaymentSource\": \"Salary\",\n" +
                "  \"repaymentAcct\": \"ACC345678\",\n" +
                "  \"interestAccrualOption\":\"90774e6c-1a13-4145-8ab8-1ba221e2b99c\",\n" +
                "  \"status\": \"Active\",\n" +
                "  \"tenantId\": \"TENANT123\",\n" +
                "  \"createdBy\": \"admin\",\n" +
                "  \"createdById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa7\",\n" +
                "  \"dateCreated\": \"2024-02-27T10:00:00Z\",\n" +
                "  \"lastModifiedById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa8\",\n" +
                "  \"lastModifiedBy\": \"admin\",\n" +
                "  \"lastModifiedDate\": \"2024-02-27T11:00:00Z\",\n" +
                "  \"approvedBy\": \"\",\n" +
                "  \"approvedById\": \"\",\n" +
                "  \"approvedDate\": \"\",\n" +
                "  \"deletedDate\": null,\n" +
                "  \"deletedById\": null,\n" +
                "  \"deleteBy\": null,\n" +
                "  \"equityContribution\": 10000,\n" +
                "  \"repaymentFrequency\": \"Custom\",\n" +
                "  \"repaymentFrequencyPeriod\": \"Month\",\n" +
                "  \"repaymentFrequencyStartDate\": \"2024-03-01\",\n" +
                "  \"repaymentFrequencyValue\": \"15\",\n" +
                "  \"repaymentPattern\": \"Fixed\",\n" +
                "  \"disbursementAccountLedgerId\": \"ledger123\",\n" +
                "  \"disbursementAccountSource\":\"69081035-4ddb-44d6-a0fe-f4c22ce59998\",\n" +
                "  \"customerCategory\": \"Regular\",\n" +
                "  \"oldData\": null,\n" +
                "  \"isNotificationEnabled\": true,\n" +
                "  \"supportingDocument\": \"document.pdf\",\n" +
                "  \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "  \"productType\": \"69081035-4ddb-44d6-a0fe-f4c22ce59777\"\n" +
                "}";

        LoanDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(LoanDto.class))).thenReturn(responseBodyWrapperDto);


            // When/Then
            try {
                mockMvc.perform(post("/api/v1/loans")
                                .contentType(MediaType.APPLICATION_JSON)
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
                "  \"customerName\": \"John Doe\",\n" +
                "  \"customerId\": \"CUST123\",\n" +
                "  \"acctNo\": \"ACC123456\",\n" +
                "  \"bvn\": \"123456789\",\n" +
                "  \"loanPurpose\": \"Home Improvement\",\n" +
                "  \"principal\": 50000.00,\n" +
                "  \"interestRate\": 6,\n" +
                "  \"tenorValue\": 12,\n" +
                "  \"tenorPeriod\": \"MONTHS\",\n" +
                "  \"isMoratoriumReq\": true,\n" +
                "  \"currency\":\"NGN\",\n" +
                "  \"moratoriumValue\": 3,\n" +
                "  \"moratoriumPeriod\": \"Months\",\n" +
                "  \"moratoriumDuration\": \"Fixed\",\n" +
                "  \"isGraceReq\": true,\n" +
                "  \"graceValue\": 1,\n" +
                "  \"gracePeriod\": \"Months\",\n" +
                "  \"disburseMethd\": \"7a687ce7-e1b3-44ac-b15c-352b75549a8c\",\n" +
                "  \"disburseAcct\": \"ACC789012\",\n" +
                "  \"disburseDate\": \"2024-03-06\",\n" +
                "  \"otherAcctNo\": \"ACC789456\",\n" +
                "  \"isDisburseNotReq\": false,\n" +
                "  \"notificationChannel\": \"Email\",\n" +
                "  \"repaymentChannel\": \"Bank Transfer\",\n" +
                "  \"repaymentSource\": \"Salary\",\n" +
                "  \"repaymentAcct\": \"ACC345678\",\n" +
                "  \"interestAccrualOption\":\"90774e6c-1a13-4145-8ab8-1ba221e2b99c\",\n" +
                "  \"status\": \"Active\",\n" +
                "  \"tenantId\": \"TENANT123\",\n" +
                "  \"createdBy\": \"admin\",\n" +
                "  \"createdById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa7\",\n" +
                "  \"dateCreated\": \"2024-02-27T10:00:00Z\",\n" +
                "  \"lastModifiedById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa8\",\n" +
                "  \"lastModifiedBy\": \"admin\",\n" +
                "  \"lastModifiedDate\": \"2024-02-27T11:00:00Z\",\n" +
                "  \"approvedBy\": \"\",\n" +
                "  \"approvedById\": \"\",\n" +
                "  \"approvedDate\": \"\",\n" +
                "  \"deletedDate\": null,\n" +
                "  \"deletedById\": null,\n" +
                "  \"deleteBy\": null,\n" +
                "  \"equityContribution\": 10000,\n" +
                "  \"repaymentFrequency\": \"Custom\",\n" +
                "  \"repaymentFrequencyPeriod\": \"Month\",\n" +
                "  \"repaymentFrequencyStartDate\": \"2024-03-01\",\n" +
                "  \"repaymentFrequencyValue\": \"15\",\n" +
                "  \"repaymentPattern\": \"Fixed\",\n" +
                "  \"disbursementAccountLedgerId\": \"ledger123\",\n" +
                "  \"disbursementAccountSource\":\"69081035-4ddb-44d6-a0fe-f4c22ce59998\",\n" +
                "  \"customerCategory\": \"Regular\",\n" +
                "  \"oldData\": null,\n" +
                "  \"isNotificationEnabled\": true,\n" +
                "  \"supportingDocument\": \"document.pdf\",\n" +
                "  \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "  \"productType\": \"69081035-4ddb-44d6-a0fe-f4c22ce59777\"\n" +
                "}";

        LoanDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(LoanDto.class))).thenReturn(responseBodyWrapperDto);


            // When/Then
            try {
                mockMvc.perform(post("/api/v1/loans/save-draft")
                                .contentType(MediaType.APPLICATION_JSON)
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
                "  \"customerName\": \"John Doe\",\n" +
                "  \"customerId\": \"CUST123\",\n" +
                "  \"acctNo\": \"ACC123456\",\n" +
                "  \"bvn\": \"123456789\",\n" +
                "  \"loanPurpose\": \"Home Improvement\",\n" +
                "  \"principal\": 50000.00,\n" +
                "  \"interestRate\": 6,\n" +
                "  \"tenorValue\": 12,\n" +
                "  \"tenorPeriod\": \"MONTHS\",\n" +
                "  \"isMoratoriumReq\": true,\n" +
                "  \"currency\":\"NGN\",\n" +
                "  \"moratoriumValue\": 3,\n" +
                "  \"moratoriumPeriod\": \"Months\",\n" +
                "  \"moratoriumDuration\": \"Fixed\",\n" +
                "  \"isGraceReq\": true,\n" +
                "  \"graceValue\": 1,\n" +
                "  \"gracePeriod\": \"Months\",\n" +
                "  \"disburseMethd\": \"7a687ce7-e1b3-44ac-b15c-352b75549a8c\",\n" +
                "  \"disburseAcct\": \"ACC789012\",\n" +
                "  \"disburseDate\": \"2024-03-06\",\n" +
                "  \"otherAcctNo\": \"ACC789456\",\n" +
                "  \"isDisburseNotReq\": false,\n" +
                "  \"notificationChannel\": \"Email\",\n" +
                "  \"repaymentChannel\": \"Bank Transfer\",\n" +
                "  \"repaymentSource\": \"Salary\",\n" +
                "  \"repaymentAcct\": \"ACC345678\",\n" +
                "  \"interestAccrualOption\":\"90774e6c-1a13-4145-8ab8-1ba221e2b99c\",\n" +
                "  \"status\": \"Active\",\n" +
                "  \"tenantId\": \"TENANT123\",\n" +
                "  \"createdBy\": \"admin\",\n" +
                "  \"createdById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa7\",\n" +
                "  \"dateCreated\": \"2024-02-27T10:00:00Z\",\n" +
                "  \"lastModifiedById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa8\",\n" +
                "  \"lastModifiedBy\": \"admin\",\n" +
                "  \"lastModifiedDate\": \"2024-02-27T11:00:00Z\",\n" +
                "  \"approvedBy\": \"\",\n" +
                "  \"approvedById\": \"\",\n" +
                "  \"approvedDate\": \"\",\n" +
                "  \"deletedDate\": null,\n" +
                "  \"deletedById\": null,\n" +
                "  \"deleteBy\": null,\n" +
                "  \"equityContribution\": 10000,\n" +
                "  \"repaymentFrequency\": \"Custom\",\n" +
                "  \"repaymentFrequencyPeriod\": \"Month\",\n" +
                "  \"repaymentFrequencyStartDate\": \"2024-03-01\",\n" +
                "  \"repaymentFrequencyValue\": \"15\",\n" +
                "  \"repaymentPattern\": \"Fixed\",\n" +
                "  \"disbursementAccountLedgerId\": \"ledger123\",\n" +
                "  \"disbursementAccountSource\":\"69081035-4ddb-44d6-a0fe-f4c22ce59998\",\n" +
                "  \"customerCategory\": \"Regular\",\n" +
                "  \"oldData\": null,\n" +
                "  \"isNotificationEnabled\": true,\n" +
                "  \"supportingDocument\": \"document.pdf\",\n" +
                "  \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "  \"productType\": \"69081035-4ddb-44d6-a0fe-f4c22ce59777\"\n" +
                "}";

        LoanDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(LoanDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(put("/api/v1/loans/4a2bfb1b-b907-41c3-8fb7-bab22c3b050e")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request))
                        .andExpect(status().isOk());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }


    @Test
    void testLoanFilter(){
        String request = "{\n" +
                "    \"loanId\": \"2aa8d2d1-8d52-4a46-9305-9251bcbdf2d7\",\n" +
                "    \"productId\": \"98765432-1098-7654-3210-987654321001\"\n" +
                "}";

        LoanDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(LoanDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(get("/api/v1/loans/filter")
                                .contentType(MediaType.APPLICATION_JSON)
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
                "  \"customerName\": \"John Doe\",\n" +
                "  \"customerId\": \"CUST123\",\n" +
                "  \"acctNo\": \"ACC123456\",\n" +
                "  \"bvn\": \"123456789\",\n" +
                "  \"loanPurpose\": \"Home Improvement\",\n" +
                "  \"principal\": 50000.00,\n" +
                "  \"interestRate\": 6,\n" +
                "  \"tenorValue\": 12,\n" +
                "  \"tenorPeriod\": \"MONTHS\",\n" +
                "  \"isMoratoriumReq\": true,\n" +
                "  \"currency\":\"NGN\",\n" +
                "  \"moratoriumValue\": 3,\n" +
                "  \"moratoriumPeriod\": \"Months\",\n" +
                "  \"moratoriumDuration\": \"Fixed\",\n" +
                "  \"isGraceReq\": true,\n" +
                "  \"graceValue\": 1,\n" +
                "  \"gracePeriod\": \"Months\",\n" +
                "  \"disburseMethd\": \"7a687ce7-e1b3-44ac-b15c-352b75549a8c\",\n" +
                "  \"disburseAcct\": \"ACC789012\",\n" +
                "  \"disburseDate\": \"2024-03-06\",\n" +
                "  \"otherAcctNo\": \"ACC789456\",\n" +
                "  \"isDisburseNotReq\": false,\n" +
                "  \"notificationChannel\": \"Email\",\n" +
                "  \"repaymentChannel\": \"Bank Transfer\",\n" +
                "  \"repaymentSource\": \"Salary\",\n" +
                "  \"repaymentAcct\": \"ACC345678\",\n" +
                "  \"interestAccrualOption\":\"90774e6c-1a13-4145-8ab8-1ba221e2b99c\",\n" +
                "  \"status\": \"Active\",\n" +
                "  \"tenantId\": \"TENANT123\",\n" +
                "  \"createdBy\": \"admin\",\n" +
                "  \"createdById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa7\",\n" +
                "  \"dateCreated\": \"2024-02-27T10:00:00Z\",\n" +
                "  \"lastModifiedById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa8\",\n" +
                "  \"lastModifiedBy\": \"admin\",\n" +
                "  \"lastModifiedDate\": \"2024-02-27T11:00:00Z\",\n" +
                "  \"approvedBy\": \"\",\n" +
                "  \"approvedById\": \"\",\n" +
                "  \"approvedDate\": \"\",\n" +
                "  \"deletedDate\": null,\n" +
                "  \"deletedById\": null,\n" +
                "  \"deleteBy\": null,\n" +
                "  \"equityContribution\": 10000,\n" +
                "  \"repaymentFrequency\": \"Custom\",\n" +
                "  \"repaymentFrequencyPeriod\": \"Month\",\n" +
                "  \"repaymentFrequencyStartDate\": \"2024-03-01\",\n" +
                "  \"repaymentFrequencyValue\": \"15\",\n" +
                "  \"repaymentPattern\": \"Fixed\",\n" +
                "  \"disbursementAccountLedgerId\": \"ledger123\",\n" +
                "  \"disbursementAccountSource\":\"69081035-4ddb-44d6-a0fe-f4c22ce59998\",\n" +
                "  \"customerCategory\": \"Regular\",\n" +
                "  \"oldData\": null,\n" +
                "  \"isNotificationEnabled\": true,\n" +
                "  \"supportingDocument\": \"document.pdf\",\n" +
                "  \"productId\": \"98765432-1098-7654-3210-987654321000\",\n" +
                "  \"productType\": \"69081035-4ddb-44d6-a0fe-f4c22ce59777\"\n" +
                "}";

        LoanDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(LoanDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(post("/api/v1/loans/request-approval/c6247feb-9ba9-44ef-8563-a6b7ba316806")
                                .contentType(MediaType.APPLICATION_JSON)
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
                "        \"loanId\": \"c6247feb-9ba9-44ef-8563-a6b7ba316806\",\n" +
                "        \"customerName\": \"John Doe\",\n" +
                "        \"customerId\": \"CUST123\",\n" +
                "        \"acctNo\": \"ACC123456\",\n" +
                "        \"bvn\": \"123456789\",\n" +
                "        \"productPurpose\": \"Home Improvement\",\n" +
                "        \"principal\": 50000.00,\n" +
                "        \"interestRate\": 5,\n" +
                "        \"tenorValue\": 12,\n" +
                "        \"tenorPeriod\": \"Months\",\n" +
                "        \"isMoratoriumReq\": true,\n" +
                "        \"moratoriumValue\": 3,\n" +
                "        \"moratoriumPeriod\": \"Months\",\n" +
                "        \"moratoriumDuration\": \"Fixed\",\n" +
                "        \"isGraceReq\": true,\n" +
                "        \"graceValue\": 1,\n" +
                "        \"gracePeriod\": \"Months\",\n" +
                "        \"disburseMethd\": \"7a687ce7-e1b3-44ac-b15c-352b75549a8c\",\n" +
                "        \"disburseAcct\": \"ACC789012\",\n" +
                "        \"disburseDate\": \"2024-03-06T00:00:00.000+00:00\",\n" +
                "        \"otherAcctNo\": \"ACC789456\",\n" +
                "        \"isDisburseNotReq\": false,\n" +
                "        \"notificationChannel\": \"Email\",\n" +
                "        \"repaymentChannel\": \"Bank Transfer\",\n" +
                "        \"repaymentSource\": \"Salary\",\n" +
                "        \"repaymentAcct\": \"ACC345678\",\n" +
                "        \"status\": \"Active\",\n" +
                "        \"tenantId\": \"TENANT123\",\n" +
                "        \"createdBy\": \"admin\",\n" +
                "        \"createdById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa7\",\n" +
                "        \"dateCreated\": \"2024-03-07T09:29:32.443+00:00\",\n" +
                "        \"lastModifiedById\": \"3fa85f64-5717-4562-b3fc-2c963f66afa8\",\n" +
                "        \"lastModifiedBy\": \"admin\",\n" +
                "        \"lastModifiedDate\": \"2024-02-27T11:00:00.000+00:00\",\n" +
                "        \"approvedBy\": \"\",\n" +
                "        \"approvedById\": null,\n" +
                "        \"approvedDate\": null,\n" +
                "        \"deletedDate\": null,\n" +
                "        \"deletedById\": null,\n" +
                "        \"deleteBy\": null,\n" +
                "        \"equityContribution\": 10000,\n" +
                "        \"repaymentFrequency\": null,\n" +
                "        \"repaymentFrequencyPeriod\": \"1\",\n" +
                "        \"repaymentFrequencyStartDate\": \"2024-03-01\",\n" +
                "        \"repaymentFrequencyValue\": \"15\",\n" +
                "        \"repaymentPattern\": null,\n" +
                "        \"disbursementAccountLedgerId\": \"ledger123\",\n" +
                "        \"customerCategory\": \"Regular\",\n" +
                "        \"loanAccount\": null,\n" +
                "        \"oldData\": null,\n" +
                "        \"supportingDocument\": \"document.pdf\",\n" +
                "        \"currency\": \"NGR\",\n" +
                "        \"channel\": null,\n" +
                "        \"draftLevel\": 0,\n" +
                "        \"applicationStage\": \"INITIATION\",\n" +
                "        \"disbursementAccountSource\": \"69081035-4ddb-44d6-a0fe-f4c22ce59998\",\n" +
                "        \"notificationEnabled\": false\n" +
                "    }";

        LoanDto loanRequest;

        {
            try {
                loanRequest = mapper.readValue(request, LoanDto.class);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            // Mocking the behavior of the loanService
            ResponseBodyWrapperDto<LoanDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), loanRequest);
            when(loanService.createLoan(any(LoanDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(post("/api/v1/loans/confirm-approval/b23a998a-ee14-4df2-a29b-268c0c08a3ae")
                                .contentType(MediaType.APPLICATION_JSON)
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
            ResponseBodyWrapperDto<LoanDto> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(createResponseStatus(), new LoanDto());
            when(loanService.createLoan(any(LoanDto.class))).thenReturn(responseBodyWrapperDto);

            try {
                mockMvc.perform(get("/api/v1/loans/all/pending-loans")
                                .contentType(MediaType.APPLICATION_JSON))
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
