package com.bazaratech.seabaas.services;


import com.bazaratech.seabaas.client.cams.CamClient;
import com.bazaratech.seabaas.client.fiscalperiod.FiscalPeriodClient;
import com.bazaratech.seabaas.dto.request.FiscalPolicyDateRequest;
import com.bazaratech.seabaas.dto.response.BusinessData;
import com.bazaratech.seabaas.dto.response.BusinessDayInfo;
import com.bazaratech.seabaas.dto.response.EocDateChangeResponse;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Objects;

@Service
public class CamsService {

    private final CamClient camClient;
    private LoggerUtil log;
    public CamsService(CamClient camClient) {
        this.camClient = camClient;
    }

    public EocDateChangeResponse.Value eocDate() {
        try {
            ResponseEntity<EocDateChangeResponse> responseDto = camClient.getBusinessDate();
            if (responseDto.getStatusCode().value() == 200 && Objects.requireNonNull(responseDto.getBody()).getResponseCode().equals("000")) {
                log.info("Error retrieving business date  details from cams: "  +  responseDto.getBody().getValue().getDate() + " " + responseDto.getBody().getValue().getNextBusinessDay());
                return responseDto.getBody().getValue();
            } else {
                log.error("Error retrieving business date  details from cams: " + Objects.requireNonNull(responseDto.getBody()).getMessage() + " " +responseDto.getBody().getErrorMessage());
                throw new BadRequestException("Error retrieving fiscal period details for Loan Request");
            }
        } catch (Exception e) {
            e.printStackTrace();
            log.error("Error retrieving fiscal period details: " + e.getMessage());
            throw new BadRequestException("Error retrieving fiscal period details for Loan Request");

        }
    }
}
