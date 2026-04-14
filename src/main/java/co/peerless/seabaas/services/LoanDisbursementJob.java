package co.peerless.seabaas.services;

import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.util.TokenContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class LoanDisbursementJob {

    private final EODService eodActivitiesService;
    private final SystemUserAuthenticationService systemUserAuthenticationService;

    @Value("${job.schedules.loan-disbursement.enabled}")
    private boolean enabled;

    @Scheduled(cron = "${job.schedules.loan-disbursement-cron}")
    public void run() {
        if (!enabled) {
            log.debug("Loan disbursement job is disabled");
            return;
        }

        try {
            String accessToken = systemUserAuthenticationService.getSystemUserToken();
            TokenContextHolder.setSystemToken(accessToken);
            TokenContextHolder.setSystemProfile(systemUserAuthenticationService.getSystemUserProfile());

            Map<String, String> loanMap = new HashMap<>();
            AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

            eodActivitiesService.processScheduledDisbursement(
                    loanMap,
                    null,
                    auditMetaInfoDto,
                    LocalDate.now()
            );
        } catch (Exception e) {
            log.error("Loan disbursement job failed", e);
        } finally {
            TokenContextHolder.clear();
            SecurityContextHolder.clearContext();
        }
    }
}
