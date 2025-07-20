package com.bazaratech.seabaas.services;


import com.bazaratech.seabaas.client.fiscalperiod.FiscalPeriodClient;
import com.bazaratech.seabaas.client.fiscalperiod.FiscalPeriodResponseDto;
import com.bazaratech.seabaas.dto.LoanDetailDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.FiscalPolicyDateRequest;
import com.bazaratech.seabaas.dto.response.BusinessData;
import com.bazaratech.seabaas.dto.response.BusinessDayInfo;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Service
public class FiscalPolicyService {

    private final FiscalPeriodClient fiscalPeriodClient;
    private LoggerUtil log;
    public FiscalPolicyService(FiscalPeriodClient fiscalPeriodClient) {
        this.fiscalPeriodClient = fiscalPeriodClient;
    }


    public BusinessData fiscalPeriodByDateCount(LocalDate currentDate, LoanDto loanDetailDto) {

        FiscalPolicyDateRequest fiscalPolicyDateRequest = new FiscalPolicyDateRequest();
        fiscalPolicyDateRequest.setDate(String.valueOf(currentDate));
        try {
            ObjectMapper mapper = new ObjectMapper();
            String token = CommonUtil.getCurrentUserToken();
            ResponseEntity<BusinessDayInfo> responseDto = fiscalPeriodClient.fiscalPeriodByDate(mapper.writeValueAsString(fiscalPolicyDateRequest), "Bearer " + token);
            if (responseDto.getStatusCode().value() == 200 && Objects.requireNonNull(responseDto.getBody()).isSuccess()) {
                return responseDto.getBody().getData();
            } else {
                throw new BadRequestException("Error retrieving fiscal period details for Loan Request");
            }
        } catch (Exception e) {
            e.printStackTrace();
            log.error("Error retrieving fiscal period details: " + e.getMessage());
            throw new BadRequestException("Error retrieving fiscal period details for Loan Request");

        }
    }
}
