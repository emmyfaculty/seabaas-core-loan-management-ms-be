package com.bazaratech.seabaas.configs;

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

}
