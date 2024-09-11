package com.bazaratech.seabaas.controller;

import static com.bazaratech.seabaas.util.Constants.*;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.response.EODResponseDto;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.model.EODAccrualRecordModel;
import com.bazaratech.seabaas.model.EODRepaymentRecordModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.repository.EODAccrualRecordRepository;
import com.bazaratech.seabaas.repository.EODRepaymentRecordRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.OverdraftContractRepository;
import com.bazaratech.seabaas.services.EODInterestAccrualService;
import com.bazaratech.seabaas.services.EODLoanRepaymentService;
import com.bazaratech.seabaas.services.EODOverdraftService;
import com.bazaratech.seabaas.services.EODService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
import java.util.concurrent.*;

@Tag(name = "EOD", description = "End of day services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/EOD")
public class EODController {
    private final EODService eodService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final LoanRepository loanRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final EODLoanRepaymentService eodLoanRepaymentService;
    private final EODInterestAccrualService eodInterestAccrualService;
    private final EODAccrualRecordRepository eodAccrualRecordRepository;
    private final EODRepaymentRecordRepository eodRepaymentRecordRepository;
    private final OverdraftContractRepository overdraftContractRepository;
    private final EODOverdraftService eodOverdraftService;

    @Qualifier("eodAsyncExecutor")
    private final AsyncTaskExecutor eodAsyncExecutor;

    

    public EODController(EODService eodService, RetrieveUserDetailsService retrieveUserDetailsService, LoanRepository loanRepository,
                         LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                         EODLoanRepaymentService eodLoanRepaymentService, EODInterestAccrualService eodInterestAccrualService, EODAccrualRecordRepository eodAccrualRecordRepository, EODRepaymentRecordRepository eodRepaymentRecordRepository,
                         AsyncTaskExecutor eodAsyncExecutor, OverdraftContractRepository overdraftContractRepository, EODOverdraftService eodOverdraftService) {
        this.eodService = eodService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.eodLoanRepaymentService = eodLoanRepaymentService;
        this.eodInterestAccrualService = eodInterestAccrualService;
        this.eodAccrualRecordRepository = eodAccrualRecordRepository;
        this.eodRepaymentRecordRepository = eodRepaymentRecordRepository;
        this.eodOverdraftService = eodOverdraftService;
        this.eodAsyncExecutor = eodAsyncExecutor;
        this.overdraftContractRepository = overdraftContractRepository;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @PreAuthorize("hasAuthority('SUPER_ADMIN')")
    @PostMapping(value = "/run", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EODResponseDto> runEodService(@RequestHeader("Authorization") String authorizationHeader, @RequestBody @Valid List<EODRunTriggerDto> eodRequestDto) {

       HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();


        Map<String, String> loanMap = new HashMap<>();

        EODRunTriggerDto eodRunTriggerLoanRepayment = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS))
                .findFirst().orElse(null);

        EODRunTriggerDto eodRunTriggerLoanAccrual = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_CUSTOMER_LOAN_ACCRUALS))
                .findFirst().orElse(null);

        EODRunTriggerDto eodRunTriggerOverdraftAccrual = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_ACCRUALS))
                .findFirst().orElse(null);

        EODRunTriggerDto eodRunTriggerOverdraftCapitalization = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_CAPITALIZATION))
                .findFirst().orElse(null);

        long disbursedLoansCount = loanRepository.countLoansByStatus(LoanStatus.DISBURSED);
        long loansDueForRepaymentCount = loanRepaymentScheduleRepository.countAllUnpaidSchedules();
        long activeOverdraftContractsCount = overdraftContractRepository.countAllByStatus(OverdraftContractStatus.ACTIVE);

        CompletableFuture.runAsync(() -> {
            //Return disbursed loans
            List<LoanModel> disbursedLoans = loanRepository.findAllByStatus(LoanStatus.DISBURSED);
            List<LoanRepaymentScheduleModel> loansDueForRepayment = loanRepaymentScheduleRepository
                    .findAllUnpaidSchedules();
            List<OverdraftContractModel> activeOverdraftContracts = overdraftContractRepository
                                .findAllByStatus(OverdraftContractStatus.ACTIVE);

            Map<UUID, ProductResponseDto> inMemoryProductCache = new HashMap<>();

            eodService.runEODService(httpServletRequest, disbursedLoans, loansDueForRepayment, loanMap);

            List<CompletableFuture<Void>> futures = new ArrayList<>();

            try {
                if (eodRunTriggerLoanAccrual != null) {
                    CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {
                        eodInterestAccrualService.processInterestAccrualForDisbursedLoans(disbursedLoans, eodRunTriggerLoanAccrual, inMemoryProductCache);

                    });
                    futures.add(future);
                }
                if (eodRunTriggerOverdraftCapitalization != null || eodRunTriggerOverdraftAccrual != null) {
                    CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {
                        eodOverdraftService.overDraftEODActivites(activeOverdraftContracts, eodRunTriggerOverdraftAccrual, eodRunTriggerOverdraftCapitalization);
                    });
                    futures.add(future);
                }
                // Wait for all futures to complete
                CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

                allOf.join();  // This will block until all futures are complete

                log.info("successfully executed overdraft and loan interest accrual activities | runEodService ");

            } catch(Exception ex) {
                log.error("Error executing overdraft and loan interest accrual activities | runEodService | {}", ex.getMessage());

            }
            if(eodRunTriggerLoanRepayment != null) {
                eodLoanRepaymentService.processEODForDueRepayments(loansDueForRepayment, eodRunTriggerLoanRepayment, inMemoryProductCache);
            }

        }, eodAsyncExecutor);

        EODResponseDto eodResponseDto = new EODResponseDto();
        eodResponseDto.setAccrualCount(disbursedLoansCount);
        eodResponseDto.setRepaymentCount(loansDueForRepaymentCount);
        eodResponseDto.setOverdraftCount(activeOverdraftContractsCount);
        eodResponseDto.setMessage("EOD Started");

        return ResponseEntity.ok(eodResponseDto);
        
    }

    @GetMapping(value = "/get-accrual-records",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<EODAccrualRecordModel>> getAccrualRecords(
            HttpServletRequest httpServletRequest) {
        return ResponseEntity.ok(eodAccrualRecordRepository.findAll());
    }

    @GetMapping(value = "/get-repayment-records",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<EODRepaymentRecordModel>> getInterestRecords(
            HttpServletRequest httpServletRequest) {
        return ResponseEntity.ok(eodRepaymentRecordRepository.findAll());
    }


}
