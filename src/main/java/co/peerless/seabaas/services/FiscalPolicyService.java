package co.peerless.seabaas.services;


import co.peerless.seabaas.client.fiscalperiod.CurrentFiscalPeriodResponseDto;
import co.peerless.seabaas.client.fiscalperiod.FiscalPeriodClient;
import co.peerless.seabaas.dto.request.FiscalPolicyDateRequest;
import co.peerless.seabaas.dto.response.BusinessData;
import co.peerless.seabaas.dto.response.BusinessDayInfo;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Objects;

@Service
public class FiscalPolicyService {

    private final FiscalPeriodClient fiscalPeriodClient;
    @Autowired
    private LoggerUtil log;
    public FiscalPolicyService(FiscalPeriodClient fiscalPeriodClient) {
        this.fiscalPeriodClient = fiscalPeriodClient;
    }


    public BusinessData fiscalPeriodByDateCount(LocalDate currentDate) {
        return getDateInfo(currentDate);
    }

    public BusinessData getDateInfo(LocalDate currentDate) {
        FiscalPolicyDateRequest fiscalPolicyDateRequest = new FiscalPolicyDateRequest();
        fiscalPolicyDateRequest.setDate(String.valueOf(currentDate));
        try {
            String token = CommonUtil.getCurrentUserToken();
            ResponseEntity<BusinessDayInfo> responseDto = fiscalPeriodClient.fiscalPeriodByDate(fiscalPolicyDateRequest, "Bearer " + token);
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

    public boolean isBusinessDay(LocalDate currentDate) {
        return getDateInfo(currentDate).isBusinessDay();
    }

    public LocalDate getCurrentFiscalYearStartDate() {
        CurrentFiscalPeriodResponseDto.CurrentFiscalPeriodData currentFiscalPeriodData = getCurrentFiscalPeriodData();
        return LocalDate.parse(currentFiscalPeriodData.getStart_date());
    }

    public LocalDate getCurrentFiscalYearEndDate() {
        CurrentFiscalPeriodResponseDto.CurrentFiscalPeriodData currentFiscalPeriodData = getCurrentFiscalPeriodData();
        return LocalDate.parse(currentFiscalPeriodData.getEnd_date());
    }

    public boolean isWithinCurrentFiscalYear(LocalDate date) {
        LocalDate startDate = getCurrentFiscalYearStartDate();
        LocalDate endDate = getCurrentFiscalYearEndDate();
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    private CurrentFiscalPeriodResponseDto.CurrentFiscalPeriodData getCurrentFiscalPeriodData() {
        try {
            String token = CommonUtil.getCurrentUserToken();
            ResponseEntity<CurrentFiscalPeriodResponseDto> responseDto =
                    fiscalPeriodClient.currentFiscalPeriod("Bearer " + token);

            if (responseDto.getStatusCode().value() == 200
                    && Objects.requireNonNull(responseDto.getBody()).isSuccess()
                    && responseDto.getBody().getData() != null
                    && responseDto.getBody().getData().getStart_date() != null
                    && responseDto.getBody().getData().getEnd_date() != null) {
                return responseDto.getBody().getData();
            }

            throw new BadRequestException("Error retrieving current fiscal period details");
        } catch (Exception e) {
            e.printStackTrace();
            log.error("Error retrieving current fiscal period details: " + e.getMessage());
            throw new BadRequestException("Error retrieving current fiscal period details");
        }
    }
}
