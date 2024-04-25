package com.bazaratech.seabaas.client.transactions;

import com.bazaratech.seabaas.dto.response.TransactionResponseBodyDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import java.util.Objects;

@Service
@Slf4j
public class AccountTransactionsRetriever {

    private final TransactionsByAccountRetrieverClient transactionsByAccountRetrieverClient;

    public AccountTransactionsRetriever(TransactionsByAccountRetrieverClient transactionsByAccountRetrieverClient) {
        this.transactionsByAccountRetrieverClient = transactionsByAccountRetrieverClient;
    }

    public TransactionResponseBodyDto fetchAllTransactionsByAccountIdAndTransactionType(String startDate, String endDate, String accountNo,
                                                                                        String transactionType, String token) {
        token = "Bearer " + token;
        log.info("access token: {}", token);
        ResponseEntity<TransactionResponseBodyDto> response = transactionsByAccountRetrieverClient.fetchAllTransactionsByAccountIdAndTransactionType(
                startDate, endDate, accountNo, transactionType, token);

        if (response.getStatusCode().is2xxSuccessful()) {
            if (!Objects.requireNonNull(response.getBody()).getTransactions().isEmpty()) {
                throw new UnProcessableEntityException("Account Holder [=" + accountNo+"] is not eligible for this loan product. " +
                        "No cash inflow (credits) transactions found for the period between " + startDate + " and " + endDate);
            }
            return response.getBody();
        } else if (response.getStatusCode().is4xxClientError()) {
            throw new NotFoundException("Account with account number: " + accountNo + " not found");
        } else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }
}
