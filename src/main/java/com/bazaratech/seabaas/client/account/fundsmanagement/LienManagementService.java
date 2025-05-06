package com.bazaratech.seabaas.client.account.fundsmanagement;

import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class LienManagementService {

    private final AccountFundsManagementClient accountFundsManagementClient;
    private final ObjectMapper mapper;

    @Autowired
    public LienManagementService(AccountFundsManagementClient accountFundsManagementClient, ObjectMapper mapper) {
        this.accountFundsManagementClient = accountFundsManagementClient;
        this.mapper = mapper;
    }

    public PlaceLienResponseDto placeLien(PlaceLienRequestDto placeLienRequest, LoanRepaymentScheduleModel repaymentSchedule) {
        String accessToken = CommonUtil.getCurrentUserToken();
        accessToken = "Bearer " + accessToken;
        log.info("access token: {}", accessToken);
        try {
            ResponseEntity<PlaceLienResponseDto> response = accountFundsManagementClient.placeLien(placeLienRequest, accessToken);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            } else {
                log.info("LienManagementService | placeLien Response | Unable to place Lien Request [{}]", mapper.writeValueAsString(placeLienRequest));
            }
        } catch (Exception exception) {
            log.error("LienManagementService | placeLien | " +
                            "Exception occurred trying place lien [lien id =" + placeLienRequest + "] from loan account {} on schedule {} | Exception details {}",
                    placeLienRequest.getAccountNo(), repaymentSchedule.getId().toString(), exception.getLocalizedMessage());

        }
        return null;
    }


    public RemoveLienResponseDto removeLien(RemoveLienRequestDto removeLienRequest, LoanRepaymentScheduleModel repaymentSchedule) {
        String accessToken = CommonUtil.getCurrentUserToken();
        accessToken = "Bearer " + accessToken;
        log.info("access token: {}", accessToken);
        try {
            ResponseEntity<RemoveLienResponseDto> response = accountFundsManagementClient.removeLien(removeLienRequest, accessToken);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            } else {
                log.info("LienManagementService | removeLien Response | Unable to remove Lien Request [{}]", removeLienRequest);
            }
        } catch (Exception exception) {
            log.error("LienManagementService | removeLien | " +
                            "Exception occurred trying remove lien [lien id =" + removeLienRequest + "] from loan account {} on schedule {} | Exception details {}",
                    removeLienRequest.getActiveLienRequestId(), repaymentSchedule.getId().toString(), exception.getLocalizedMessage());

        }
        return null;
    }
}
