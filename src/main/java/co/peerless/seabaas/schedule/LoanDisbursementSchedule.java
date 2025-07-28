package co.peerless.seabaas.schedule;


import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.services.CamsService;
import co.peerless.seabaas.services.LoanDisbursementService;
import co.peerless.seabaas.util.CommonUtil;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@AllArgsConstructor
@ConditionalOnProperty(
        name = "job.schedules.loan-disbursement.enabled",
        havingValue = "true"
)
public class LoanDisbursementSchedule {

    private final LoanRequestRepository loanRequestRepository;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanTranchRepository loanTranchRepository;
    private final CamsService camsService;
    private SystemUserAuthenticationService systemUserAuthenticationService;



    @Scheduled(cron = "${job.schedules.loan-disbursement-cron}")
    @Transactional
    @SchedulerLock(
            name = "loan-repayment-task",
            lockAtMostFor = "5m",                      // Maximum lock duration
            lockAtLeastFor = "2m"
    )
    public void loanDisbursement() {
        try {
            String currentDate = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            log.info(" :: Running loan schedule disbursement... " + currentDate);
            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error Running loan schedule disbursement");
            }
            Map<String, String> loanMap = new HashMap<>();
            LocalDate localDate = LocalDate.parse(businessData.getDate());
            processScheduledDisbursement(loanMap, localDate);
        } catch (Exception exception) {
            exception.printStackTrace();
            log.error("::: Running loan schedule disbursement job: " + exception.getMessage());
        }
    }


    private void processScheduledDisbursement(Map<String, String> loanMap, LocalDate cobDate) {
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

        log.info("Processing Loan disbursement for processScheduledDisbursement " + cobDate);
        String accessToken = systemUserAuthenticationService.getSystemUserToken();
        loanRequestRepository
                .findAllByStatusInAndLoanTypeNameIn(Arrays.asList(LoanStatus.APPROVED),
                        Arrays.asList(LoanTypesEnum.CORPORATE.name(),
                                LoanTypesEnum.INDIVIDUAL.name()))
                .stream()
                .filter((loanRequestModel) -> CommonUtil.hasAnyDueDisbursement(loanRequestModel, cobDate))
                .filter((loanRequestModel) -> loanRequestModel.getLoanAccount() != null)
                .forEach(loanRequest -> {
                    log.info("Processing Loan disbursement for Loan Request ID ["
                            + loanRequest.getRequestId() + "]");
                    try {
                        Collection<LoanTranchModel> loanDisbursements = loanTranchRepository
                                .findAllByRequestId(loanRequest.getRequestId());
                        loanDisbursementService.disburseLoanToCustomer(loanRequest,
                                loanDisbursements, loanMap,
                                auditMetaInfoDto);
                    } catch (Exception e) {
                        log.error(
                                "EodActivitiesService | Error disbursing loan for Loan Request ID ["
                                        + loanRequest.getLoanId() + "]",
                                e);
                        return;
                    }
                });
    }


}
