package co.peerless.seabaas.client.transactions;

import co.peerless.seabaas.dto.response.TransactionResponseBodyDto;
import co.peerless.seabaas.exceptions.InsufficientFundsException;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.NotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@Slf4j
public class AccountTransactionsRetriever {

    private final TransactionsByAccountRetrieverClient transactionsByAccountRetrieverClient;
    private final TransactionStatusQueryClient transactionStatusQueryClient;

    public AccountTransactionsRetriever(TransactionsByAccountRetrieverClient transactionsByAccountRetrieverClient,
                                        TransactionStatusQueryClient transactionStatusQueryClient) {
        this.transactionsByAccountRetrieverClient = transactionsByAccountRetrieverClient;
        this.transactionStatusQueryClient = transactionStatusQueryClient;
    }

    public TransactionResponseBodyDto fetchAllTransactionsByAccountIdAndTransactionType(String startDate, String endDate, String accountNo,
                                                                                        String transactionType) {
        ResponseEntity<TransactionResponseBodyDto> response = transactionsByAccountRetrieverClient.fetchAllTransactionsByAccountIdAndTransactionType(
                startDate, endDate, accountNo, transactionType);

        if (response.getStatusCode().is2xxSuccessful()) {
            if (Objects.requireNonNull(response.getBody()).getTransactions().isEmpty()) {
                throw new InsufficientFundsException("Not Eligible. There is zero turnover for the period: " + startDate + " to " + endDate);
            }
            return response.getBody();
        } else if (response.getStatusCode().is4xxClientError()) {
            throw new NotFoundException("Account with account number: " + accountNo + " not found");
        } else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }

    public TransactionResponseBodyDto getTransactionByRequestId(String requestId) {
        try {
            ResponseEntity<TransactionResponseBodyDto> response = transactionStatusQueryClient.getTransactionByRequestId(requestId);

            if (response.getStatusCode().is2xxSuccessful()) {
                if (Objects.requireNonNull(response.getBody()).getTransactions().isEmpty()) {
                    log.error("No transaction(s) found with request id [{}]", requestId);
                }
                return response.getBody();
            }
        } catch (Exception exception) {
            log.error("Exception occurred while querying status of transaction with requestId [{}] Exception details: {} ", requestId , exception.getLocalizedMessage());
        }
        return null;
    }
}
