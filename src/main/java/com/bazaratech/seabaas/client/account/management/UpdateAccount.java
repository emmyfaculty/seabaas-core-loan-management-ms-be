package com.bazaratech.seabaas.client.account.management;

import com.bazaratech.seabaas.exceptions.InternalErrorException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class UpdateAccount {

    private final AccountManagementClient accountManagementClient;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public UpdateAccount(AccountManagementClient accountManagementClient) {
        this.accountManagementClient = accountManagementClient;
    }

    public AccountUpdateResponseDto updateAccountDetails(AccountUpdateRequestDto requestDto, String token) {
        token = "Bearer " + token;
        log.info("access token: {}", token);
        ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient.updateAccount(requestDto, token);

        if (response.getStatusCode().is2xxSuccessful()) {
            return response.getBody();
        } else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }
}
