package com.bazaratech.seabaas.schedule;


import com.bazaratech.seabaas.client.auth.SystemUserAuthenticationService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AuditMetaInfoDto;
import com.bazaratech.seabaas.dto.response.BusinessData;
import com.bazaratech.seabaas.dto.response.EocDateChangeResponse;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.model.lms.LoanTranchModel;
import com.bazaratech.seabaas.repository.lms.LoanRequestRepository;
import com.bazaratech.seabaas.repository.lms.LoanTranchRepository;
import com.bazaratech.seabaas.services.CamsService;
import com.bazaratech.seabaas.services.FiscalPolicyService;
import com.bazaratech.seabaas.services.LoanDisbursementService;
import com.bazaratech.seabaas.util.CommonUtil;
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
                                auditMetaInfoDto, accessToken);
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
