package co.peerless.seabaas.services;


import co.peerless.seabaas.client.fiscalperiod.FiscalPeriodClient;
import co.peerless.seabaas.dto.request.FiscalPolicyDateRequest;
import co.peerless.seabaas.dto.response.BusinessData;
import co.peerless.seabaas.dto.response.BusinessDayInfo;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Objects;

@Service
public class FiscalPolicyService {

    private final FiscalPeriodClient fiscalPeriodClient;
    private LoggerUtil log;
    public FiscalPolicyService(FiscalPeriodClient fiscalPeriodClient) {
        this.fiscalPeriodClient = fiscalPeriodClient;
    }


    public BusinessData fiscalPeriodByDateCount(LocalDate currentDate) {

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
