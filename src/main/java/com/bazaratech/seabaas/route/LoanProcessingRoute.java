package com.bazaratech.seabaas.route;

import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.services.EODInterestAccrualService;
import com.bazaratech.seabaas.util.CommonUtil;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.*;

import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class LoanProcessingRoute extends RouteBuilder {

    private final LoanRepository loanRepository;
    private final CommonUtil commonUtil;
    private final EODInterestAccrualService eodInterestAccrualService;

    public LoanProcessingRoute(LoanRepository loanRepository, CommonUtil commonUtil, EODInterestAccrualService eodInterestAccrualService) {
        this.loanRepository = loanRepository;
        this.commonUtil = commonUtil;
        this.eodInterestAccrualService = eodInterestAccrualService;
    }

    @Override
    public void configure() {
        // Handle any exceptions in the route
        onException(Exception.class).log("Error processing loan batch: ${exception}").handled(true);

        from("direct:startLoanProcessing").routeId("loanProcessingRoute").log("Route triggered with headers: ${headers}").process(exchange -> {

            Map<UUID, ProductResponseDto> inMemoryProductCache = new HashMap<>();
            exchange.setProperty("inMemoryProductCache", inMemoryProductCache);
            EODRunTriggerDto eodRunTriggerLoanAccrual = exchange.getIn().getHeader("eodRunTriggerLoanAccrual", EODRunTriggerDto.class);
//            Map<UUID, ProductResponseDto> inMemoryProductCache = exchange.getIn().getHeader("inMemoryProductCache", Map.class);
            List<EODRunTriggerDto> eodRequestDto = exchange.getIn().getHeader("eodRequestDto", List.class);
            Integer page = exchange.getIn().getHeader("page", Integer.class);
            Boolean isLastPage = exchange.getIn().getHeader("isLastPage", Boolean.class);

            // Set properties for pagination
            exchange.setProperty("eodRunTriggerLoanAccrual", eodRunTriggerLoanAccrual);
            exchange.setProperty("inMemoryProductCache", inMemoryProductCache);
            exchange.setProperty("eodRequestDto", eodRequestDto);
            exchange.setProperty("page", page);
            exchange.setProperty("isLastPage", isLastPage);
        }).loopDoWhile(exchange -> {
            Integer page = exchange.getProperty("page", Integer.class);
            Boolean isLast = exchange.getProperty("isLastPage", Boolean.class);

            log.info("================ isLast " + isLast);
            log.info("================ page " + page);
            return page != null && !isLast;
        }).process(exchange -> {
            // Fetch loans for the current page
            Integer page = exchange.getProperty("page", Integer.class);
            int batchSize = 50;

            Page<LoanModel> loanPage = loanRepository.findAllByStatusPaginated(LoanStatus.DISBURSED, PageRequest.of(page, batchSize));
            log.info("loanPage ========= " + loanPage.isLast());
            exchange.setProperty("loanPage", loanPage);
            exchange.setProperty("disbursedLoans", loanPage.getContent());
            exchange.setProperty("isLastPage", loanPage.isLast());

            // Log batch details
            log.info(String.format("Processing batch %d: %d loans%n", page + 1, loanPage.getContent().size()));
        }).split().exchange(exchange -> exchange.getProperty("disbursedLoans", List.class)).parallelProcessing().to("direct:processInterestAccrual", "direct:processLoanPerformance").end().process(exchange -> {
            // Increment page for the next iteration
            Integer page = exchange.getProperty("page", Integer.class);
            exchange.setProperty("page", page + 1);
        }).end().log("All batches processed successfully.");

        from("direct:processInterestAccrual").log("Processing interest accrual for loans").process(exchange -> {
            List<LoanModel> disbursedLoans = exchange.getProperty("disbursedLoans", List.class);
            EODRunTriggerDto eodRunTriggerLoanAccrual = exchange.getProperty("eodRunTriggerLoanAccrual", EODRunTriggerDto.class);
            Map<UUID, ProductResponseDto> inMemoryProductCache = exchange.getProperty("inMemoryProductCache", Map.class);
            eodInterestAccrualService.processInterestAccrualForDisbursedLoansPerProduct(disbursedLoans, eodRunTriggerLoanAccrual, inMemoryProductCache, false);
            System.out.println("Completed interest accrual processing.");
        });

        from("direct:processLoanPerformance").log("Processing loan performance for loans").process(exchange -> {
            List<LoanModel> disbursedLoans = exchange.getProperty("disbursedLoans", List.class);
            List<EODRunTriggerDto> eodRequestDto = exchange.getProperty("eodRequestDto", List.class);
            disbursedLoans.parallelStream().forEach(loan -> {
                commonUtil.loanPerformance(loan, eodRequestDto.get(0).getCobDate());
            });
            log.info("Completed loan performance processing.");
        });
    }
}
