package com.bazaratech.seabaas.batch.portifolio;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.model.ConsumedPortfolioModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.ConsumedPortfolioRepo;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.LoanRequestRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
public class PortfolioLimitService {
    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final AccountRetrieverClient accountRetrieverClient;
    ObjectMapper objectMapper =  new ObjectMapper();
    private final ConsumedPortfolioRepo consumedPortfolioRepo;

    public PortfolioLimitService(LoanRepository loanRepository, LoanRequestRepository loanRequestRepository, AccountRetrieverClient accountRetrieverClient, ConsumedPortfolioRepo consumedPortfolioRepo) {
        this.loanRepository = loanRepository;
        this.loanRequestRepository = loanRequestRepository;
        this.accountRetrieverClient = accountRetrieverClient;
        this.consumedPortfolioRepo = consumedPortfolioRepo;
    }

    @Scheduled(cron = "${job.schedules.consumed-portfolio-cron}")
    public void computedBalance(){
        Map<UUID, BigDecimal> map1 = getPrincipalSumGroupedByProductId();
        Map<UUID, BigDecimal> map2 = getLoanBalancesGroupedByProductId();
        Map<UUID, BigDecimal> combinedMap = combineMaps(map1, map2);

        //persist the responses
        log.info("PortfolioLimitService | computedBalance | combinedMap: {}",combinedMap);
        saveCombinedMap(combinedMap);

        log.info("PortfolioLimitService | ScheduledJob | Done");

    }

    private Map<UUID, BigDecimal> getPrincipalSumGroupedByProductId() {
        List<Object[]> resultList = loanRequestRepository.findPrincipalSumByProductId();

        Map<UUID, BigDecimal> principalSumByProduct = new HashMap<>();

        for (Object[] result : resultList) {
            UUID productId = (UUID) result[0];
            BigDecimal principalSum = (BigDecimal) result[1];
            principalSumByProduct.put(productId, principalSum);
        }

        return principalSumByProduct;
    }


    private Map<UUID, BigDecimal> getLoanBalancesGroupedByProductId() {
        // Retrieve all active loans
        List<LoanModel> activeLoans = loanRepository.findAllActiveLoans();

        // Map to store the sum of balances per productId
        Map<UUID, BigDecimal> balanceMap = new HashMap<>();

        // Group loans by productId
        activeLoans.stream()
                .collect(Collectors.groupingBy(LoanModel::getProductId))
                .forEach((productId, loans) -> {

                    BigDecimal totalBalance = loans.stream()
                            .map(loan -> {
                                // Call third-party API to get balance for each loanAccount
                                BigDecimal balance = getLoanBalance(loan.getLoanAccount());
                                return balance != null ? balance : BigDecimal.ZERO;
                            })
                            .reduce(BigDecimal.ZERO, BigDecimal::add); // Sum up the balances

                    // Put the sum of balances in the map
                    balanceMap.put(productId, totalBalance);
                });

        return balanceMap;
    }

    @SneakyThrows
    private BigDecimal getLoanBalance(String loanAccount) {
        String accessToken = "";//CommonUtil.getCurrentUserToken() != null ? CommonUtil.getCurrentUserToken(): "";
        ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient.fetchAccountDetails(loanAccount, CommonUtil.prependBearerToAccessToken(accessToken));
        log.info("PortfolioLimitService | getLoanBalance | getLoanBalance: {}",objectMapper.writeValueAsString(accountdetails));
        BigDecimal balance = BigDecimal.ZERO;
        if (accountdetails != null && accountdetails.getBody() != null && accountdetails.getBody().getValue() != null)
            balance = accountdetails.getBody().getValue().getAvailableBalance();

        return balance;
    }

    private static Map<UUID, BigDecimal> combineMaps(Map<UUID, BigDecimal> map1, Map<UUID, BigDecimal> map2) {
        // Create a new map to store the result
        Map<UUID, BigDecimal> combinedMap = new HashMap<>(map1);

        // Iterate through the second map and add values to the combinedMap
        for (Map.Entry<UUID, BigDecimal> entry : map2.entrySet()) {
            UUID productId = entry.getKey();
            BigDecimal principalAmount = entry.getValue();

            // If the productId exists in the combinedMap, sum the principals
            combinedMap.merge(productId, principalAmount, BigDecimal::add);
        }

        return combinedMap;
    }

    @Transactional
    public void saveCombinedMap(Map<UUID, BigDecimal> combinedMap) {
        List<ConsumedPortfolioModel> portfoliosToSave = new ArrayList<>();

        for (Map.Entry<UUID, BigDecimal> entry : combinedMap.entrySet()) {
            UUID productId = entry.getKey();
            BigDecimal portfolioValue = entry.getValue();

            // Filter out entries with null keys
            if (productId == null) {
                continue;
            }

            // Check if the record already exists
            Optional<ConsumedPortfolioModel> consumedPortfolioOptional = consumedPortfolioRepo.findByProductId(productId);
            ConsumedPortfolioModel consumedPortfolio;

            if (consumedPortfolioOptional.isPresent()) {
                // Update existing entity
                consumedPortfolio = consumedPortfolioOptional.get();
                consumedPortfolio.setConsumedValue(portfolioValue);
                consumedPortfolio.setDateComputed(Timestamp.from(Instant.now()));
            } else {
                // Create new entity
                consumedPortfolio = new ConsumedPortfolioModel();
                consumedPortfolio.setProductId(productId);
                consumedPortfolio.setConsumedValue(portfolioValue);
                consumedPortfolio.setDateComputed(Timestamp.from(Instant.now()));
            }

            portfoliosToSave.add(consumedPortfolio);
        }

        // Save all entities in one batch
        consumedPortfolioRepo.saveAll(portfoliosToSave);
    }

}
