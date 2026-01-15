package co.peerless.seabaas.services;

import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.util.LoggerUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class BulkLoanUploadAsyncProcessor {

    @Autowired
    private LoggerUtil log;

    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final SystemUserAuthenticationService systemUserAuthenticationService;
    private final CamsService camsService;

    public BulkLoanUploadAsyncProcessor(RetrieveUserDetailsService retrieveUserDetailsService,
                                        SystemUserAuthenticationService systemUserAuthenticationService,
                                        CamsService camsService) {
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.systemUserAuthenticationService = systemUserAuthenticationService;
        this.camsService = camsService;
    }

    @Async
    public void processBulkLoanUploadRequestsAsync(List<LoanUploadModel> loanRequests) {
        try {
            if (loanRequests == null || loanRequests.isEmpty()) {
                log.info("No loan requests provided for async processing");
                return;
            }

            log.info("Starting async processing of {} bulk loan upload requests", loanRequests.size());

            // Filter only PENDING records for processing - skip FAILED and already processed records
            List<LoanUploadModel> pendingRequests = loanRequests.stream()
                    .filter(loan -> loan != null && "PENDING".equals(loan.getValidationStatus()))
                    .collect(Collectors.toList());

            if (pendingRequests.isEmpty()) {
                log.info("No pending loan requests to process. All {} requests were either successful, failed, or already processed.", loanRequests.size());
                return;
            }

            log.info("Processing {} pending loan requests asynchronously (filtered from {} total requests)",
                    pendingRequests.size(), loanRequests.size());

            String accessToken = systemUserAuthenticationService.getSystemUserToken();
            log.info("Retrieved system user access token for loan processing");

            DecodeDto decodeDto = new DecodeDto();
            decodeDto.setToken(accessToken);
            UserProfileDto userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto, accessToken);
            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }


            // Delegate to actual processing - only PENDING records
            processLoanUploadRequests(new ArrayList<>(pendingRequests), decodeDto, userProfile, businessData.getDate());

            log.info("Completed async processing of {} pending bulk loan upload requests", pendingRequests.size());
        } catch (Exception e) {
            log.error("Error processing bulk loan upload requests asynchronously: {}", e.getMessage(), e);
        }
    }

    private void processLoanUploadRequests(List<LoanUploadModel> loanRequests,
                                          DecodeDto decodeDto,
                                          UserProfileDto userProfile,
                                          String businessDate) {
        try {

            for (LoanUploadModel uploadModel : loanRequests) {}

        } catch (Exception e) {
            log.error("Error processing loan upload requests: {}", e.getMessage(), e);
        }
    }
}
