package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;
import com.bazaratech.seabaas.services.LoanService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
                "  \"productPurpose\": \"Home Improvement\",\n" +
                "  \"principal\": 50000.00,\n" +
                "  \"interestRate\": 5,\n" +
                "  \"tenorValue\": 12,\n" +
                "  \"tenorPeriod\": \"MONTHS\",\n" +
                "  \"isMoratoriumReq\": true,\n" +
                "  \"Currency\":\"NRA\",\n" +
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
                "  \"requestStatus\": \"Active\",\n" +
                "  \"equityContribution\": 10000,\n" +
                "  \"repaymentFrequency\": \"Monthly\",\n" +
                "  \"repaymentFrequencyPeriod\": \"1\",\n" +
                "  \"repaymentFrequencyStartDate\": \"2024-03-01\",\n" +
                "  \"repaymentFrequencyValue\": \"15\",\n" +
                "  \"repaymentPattern\": \"Fixed\",\n" +
                "  \"disbursementAccountLedgerId\": \"ledger123\",\n" +
                "  \"disbursementAccountSource\":\"69081035-4ddb-44d6-a0fe-f4c22ce59998\",\n" +
                "  \"customerCategory\": \"Regular\",\n" +
                "  \"oldData\": null,\n" +
                "  \"isNotificationEnabled\": true,\n" +
                "  \"supportingDocument\": \"document.pdf\",\n" +
                "  \"productId\": \"98765432-1098-7654-3210-987654321000\"\n" +
                "}\n";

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
    void testUpdateLoan() {
        final String request = "{\n" +
                "  \"customerName\": \"John Doe\",\n" +
                "  \"customerId\": \"CUST123\",\n" +
                "  \"acctNo\": \"ACC123456\",\n" +
                "  \"bvn\": \"123456789\",\n" +
                "  \"productPurpose\": \"Home Improvement\",\n" +
                "  \"principal\": 50000.00,\n" +
                "  \"interestRate\": 5,\n" +
                "  \"tenorValue\": 12,\n" +
                "  \"tenorPeriod\": \"MONTHS\",\n" +
                "  \"isMoratoriumReq\": true,\n" +
                "  \"Currency\":\"NRA\",\n" +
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
                "  \"requestStatus\": \"Active\",\n" +
                "  \"equityContribution\": 10000,\n" +
                "  \"repaymentFrequency\": \"Monthly\",\n" +
                "  \"repaymentFrequencyPeriod\": \"1\",\n" +
                "  \"repaymentFrequencyStartDate\": \"2024-03-01\",\n" +
                "  \"repaymentFrequencyValue\": \"15\",\n" +
                "  \"repaymentPattern\": \"Fixed\",\n" +
                "  \"disbursementAccountLedgerId\": \"ledger123\",\n" +
                "  \"disbursementAccountSource\":\"69081035-4ddb-44d6-a0fe-f4c22ce59998\",\n" +
                "  \"customerCategory\": \"Regular\",\n" +
                "  \"oldData\": null,\n" +
                "  \"isNotificationEnabled\": true,\n" +
                "  \"supportingDocument\": \"document.pdf\",\n" +
                "  \"productId\": \"98765432-1098-7654-3210-987654321000\"\n" +
                "}\n";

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



    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

}
