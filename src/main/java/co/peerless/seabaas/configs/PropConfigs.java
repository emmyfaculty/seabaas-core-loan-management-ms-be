package co.peerless.seabaas.configs;

import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Getter @Setter
public class PropConfigs {
    @Value("${params.account-opening.freeze-code}")
    String freezeCode;

    @Value("${params.account-opening.account-type}")
    String accountType;

    @Value("${params.account-opening.credit-bal-update-frequency}")
    String creditBalUpdateFreq;

    @Value("${params.account-opening.debit-bal-update-frequency}")
    String debitBalUpdateFreq;
    @Value("${params.account-opening.max-balance}")
    String maxBalance;
    @Value("${params.account-opening.max-daily-credit}")
    String maxDailyCredit;
    @Value("${params.account-opening.max-daily-debit}")
    String maxDailyDebit;
    @Value("${params.account-opening.max-one-time-debit}")
    String maxOneTimeDebit;
    @Value("${params.account-opening.min-balance}")
    String minBalance;

    @Value("${params.account-opening.account-category}")
    String accountCategory;

    @Value("${client.integrations.minio-endpoint}")
    String minioEndpoint;
    @Value("${client.integrations.minio-access-key}")
    String minioAccessKey;
    @Value("${client.integrations.minio-secret-key}")
    String minioSecretKey;

    @Value("${client.integrations.minio-secure-port}")
    int minioSecurePort;
    @Value("${client.integrations.minio-endpoint-secure}")
    Boolean isMinioEndpointSecure;
    @Value("${client.integrations.minio-collateral-bucket}")
    String collateralBucketName;
    @Value("${proc.queue-size}")
    String configuredQueueSize;

    @Value("${proc.threads}")
    String numberOfThreads;

    @Value("${spring.redis.lock-expiration-in-seconds}")
    private String lockExpirationInSeconds;

    @Value("${kafka.topic.overdraft-accrual}")
    private String overdraftAccrualTopic;

    @Value("${kafka.topic.loan-repayment}")
    private String loanRepaymentTopic;

    @Value("${kafka.topic.overdraft-capitalization}")
    private String overdraftCapitalizationTopic;

    @Value("${kafka.topic.loan-accrual}")
    private String loanAccrualTopic;

    @Value("${kafka.group-id}")
    private String eodGroup;

    @Value("${kafka.bootstrap-servers}")
    private String bootStrapServers;

    @Value("${postMigratedLoans}")
    private boolean postMigratedLoans;

    @Value("${mergeMigratedLoans}")
    private boolean mergeMigratedLoans;



}
