package com.bazaratech.seabaas.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.bazaratech.seabaas.services.*;
import com.bazaratech.seabaas.util.LoggerUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.request.SingleLoanAccuralRequestDto;
import com.bazaratech.seabaas.dto.request.SingleLoanRepaymentRequestDto;
import com.bazaratech.seabaas.dto.response.EODResponseDto;
import com.bazaratech.seabaas.dto.response.SingleLoanAccuralResponseDto;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.model.lms.EODAccrualRecordModel;
import com.bazaratech.seabaas.model.lms.EODRepaymentRecordModel;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.repository.cams.CamsOverdraftBalanceRepository;
import com.bazaratech.seabaas.repository.lms.EODAccrualRecordRepository;
import com.bazaratech.seabaas.repository.lms.EODRepaymentRecordRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.OverdraftContractRepository;
import com.bazaratech.seabaas.services.model.RepaymentProcessingResult;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Defines End of Day APIs
 */
@Tag(name = "EOD", description = "End of day services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/EOD")
public class EODController {
    private final EODService eodService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
//    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final LoanRepository loanRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final EODLoanRepaymentService eodLoanRepaymentService;
    private final EODInterestAccrualService eodInterestAccrualService;
    private final EODAccrualRecordRepository eodAccrualRecordRepository;
    private final EODRepaymentRecordRepository eodRepaymentRecordRepository;
    private final OverdraftContractRepository overdraftContractRepository;
    private final EODOverdraftService eodOverdraftService;
    private final EODAccrualService eodAccrualService;
    private final EodInterestAndPenalAccrualService eodInterestAndPenalAccrualService;

    private final OverdraftService overdraftService;
    private final CamsOverdraftBalanceRepository camsOverdraftBalanceRepository;

    private final CommonUtil commonUtil;
    @Autowired
    private LoggerUtil log;

    @Qualifier("eodAsyncExecutor")
    private final AsyncTaskExecutor eodAsyncExecutor;

    public EODController(EODService eodService, RetrieveUserDetailsService retrieveUserDetailsService,
                         LoanRepository loanRepository,
                         LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                         EODLoanRepaymentService eodLoanRepaymentService, EODInterestAccrualService eodInterestAccrualService,
                         EODAccrualRecordRepository eodAccrualRecordRepository,
                         EODRepaymentRecordRepository eodRepaymentRecordRepository,
                         AsyncTaskExecutor eodAsyncExecutor, OverdraftContractRepository overdraftContractRepository,
                         EODOverdraftService eodOverdraftService, EODAccrualService eodAccrualService, EodInterestAndPenalAccrualService eodInterestAndPenalAccrualService, OverdraftService overdraftService, CamsOverdraftBalanceRepository camsOverdraftBalanceRepository, CommonUtil commonUtil) {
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
        this.eodAccrualService = eodAccrualService;
        this.eodInterestAndPenalAccrualService = eodInterestAndPenalAccrualService;
        this.overdraftService = overdraftService;
        this.camsOverdraftBalanceRepository = camsOverdraftBalanceRepository;
        this.commonUtil = commonUtil;

    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    /**
     * Defines endpoint for triggering End of Day
     * @param authorizationHeader - The authorization token
     * @param eodRequestDto - The EOD payload containing specifications of the jobs to be ran.
     * @return - Execution response
     */
    @PostMapping(value = "/run", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EODResponseDto> runEodService(
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid List<EODRunTriggerDto> eodRequestDto) {

        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Map<String, String> loanMap = new HashMap<>();

        long loansForInterestAccrual = loanRepository.countLoansByStatus(LoanStatus.DISBURSED);
        long loansDueForRepaymentCount = loanRepaymentScheduleRepository.countAllUnpaidSchedules();
        long activeOverdraftContractsCount = overdraftContractRepository
                .countAllByStatus(OverdraftContractStatus.ACTIVE);

        eodService.runEODService(httpServletRequest, loanMap, eodRequestDto);
        // eodService.runNewEODService(httpServletRequest, loanMap, eodRequestDto);

        EODResponseDto eodResponseDto = new EODResponseDto();
        eodResponseDto.setAccrualCount(loansForInterestAccrual);
        eodResponseDto.setRepaymentCount(loansDueForRepaymentCount);
        eodResponseDto.setOverdraftCount(activeOverdraftContractsCount);
        eodResponseDto.setMessage("EOD Started");

        return ResponseEntity.ok(eodResponseDto);

    }



    @PostMapping(value = "/run/accrual", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EODResponseDto> runEodAccrualService(
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid List<EODRunTriggerDto> eodRequestDto) {

        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Map<String, String> loanMap = new HashMap<>();

        long loansForInterestAccrual = loanRepository.countLoansByStatus(LoanStatus.DISBURSED);
        long loansDueForRepaymentCount = loanRepaymentScheduleRepository.countAllUnpaidSchedules();
        long activeOverdraftContractsCount = overdraftContractRepository
                .countAllByStatus(OverdraftContractStatus.ACTIVE);

        eodAccrualService.processEODAccrualInterest(eodRequestDto);
        // eodService.runNewEODService(httpServletRequest, loanMap, eodRequestDto);

        EODResponseDto eodResponseDto = new EODResponseDto();
        eodResponseDto.setAccrualCount(loansForInterestAccrual);
        eodResponseDto.setRepaymentCount(loansDueForRepaymentCount);
        eodResponseDto.setOverdraftCount(activeOverdraftContractsCount);
        eodResponseDto.setMessage("EOD Started");

        return ResponseEntity.ok(eodResponseDto);

    }


    @PostMapping(value = "/run/test", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EODResponseDto> runEodAccrualServiceTest(
//            @RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid List<EODRunTriggerDto> eodRequestDto) {

        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Map<String, String> loanMap = new HashMap<>();

        long loansForInterestAccrual = loanRepository.countLoansByStatus(LoanStatus.DISBURSED);
        long loansDueForRepaymentCount = loanRepaymentScheduleRepository.countAllUnpaidSchedules();
        long activeOverdraftContractsCount = overdraftContractRepository
                .countAllByStatus(OverdraftContractStatus.ACTIVE);

        eodInterestAndPenalAccrualService.processEODAccrualInterest(eodRequestDto);
        // eodService.runNewEODService(httpServletRequest, loanMap, eodRequestDto);

        EODResponseDto eodResponseDto = new EODResponseDto();
        eodResponseDto.setAccrualCount(loansForInterestAccrual);
        eodResponseDto.setRepaymentCount(loansDueForRepaymentCount);
        eodResponseDto.setOverdraftCount(activeOverdraftContractsCount);
        eodResponseDto.setMessage("EOD Started");

        return ResponseEntity.ok(eodResponseDto);

    }

    /**
     * Defines the endpoint to fetch all accruals
     * @param httpServletRequest
     * @return - List of all accrued records
     */
    @GetMapping(value = "/get-accrual-records",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<EODAccrualRecordModel>> getAccrualRecords(
            HttpServletRequest httpServletRequest) {
        return ResponseEntity.ok(eodAccrualRecordRepository.findAll());
    }

    /**
     * Defines the endpoint to fetch all repayment records
     * @param httpServletRequest
     * @return - List of all repayment records
     */
    @GetMapping(value = "/get-repayment-records",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<EODRepaymentRecordModel>> getInterestRecords(
            HttpServletRequest httpServletRequest) {
        return ResponseEntity.ok(eodRepaymentRecordRepository.findAll());
    }

    // added for testing
    @GetMapping(value = "/initiate-categorisation", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<String> initiateCapitalization(
            HttpServletRequest httpServletRequest) {

        List<LoanModel> disbursedLoans = loanRepository.findAllByStatus(LoanStatus.DISBURSED);
        // List<LoanModel> disbursedLoans = loanRepository.findAll();

        List<String> response = new ArrayList<>();
        response.add("Initiating categorization for " + disbursedLoans.size() + " loans");

        for (LoanModel loan : disbursedLoans) {
            try {
                commonUtil.loanPerformance(loan, LocalDate.now());
                response.add("Categorizing loan: ");
            } catch (Exception e) {
                log.error("Error categorizing loan: " + loan.getLoanId(), e);
                response.add("Error categorizing loan: " + e.getMessage() + loan.getLoanId());
            }

        }

        return response;
    }

    // @GetMapping(value = "/get-cams-overdraft-balance/{accountNumber}", produces = MediaType.APPLICATION_JSON_VALUE)
    // public ResponseEntity<BigDecimal> getCamsOverdraftBalance(
    //         HttpServletRequest httpServletRequest, @PathVariable String accountNumber) {
    //     // -0062106723
    //     return ResponseEntity.ok(overdraftService.getAccountOverdraftBalance(accountNumber));
    // }


    @PostMapping(value = "/trigger-individual-loan-accrual", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SingleLoanAccuralResponseDto> runEodService(@RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid SingleLoanAccuralRequestDto singleLoanAccuralRequestDto) {

                try {
                    SingleLoanAccuralResponseDto singleLoanAccuralResponseDto = eodInterestAccrualService.triggerIndividualLoanAccrual(singleLoanAccuralRequestDto);
                    return ResponseEntity.ok(singleLoanAccuralResponseDto);
                } catch (Exception e) {
                    log.error("Error triggering individual loan accrual", e);
                    SingleLoanAccuralResponseDto singleLoanAccuralResponseDto = new SingleLoanAccuralResponseDto();
                    singleLoanAccuralResponseDto.setMessage(e.getMessage());
                    singleLoanAccuralResponseDto.setAccuredInterest(BigDecimal.ZERO);
                    singleLoanAccuralResponseDto.setDaysAccrued(0);
                    singleLoanAccuralResponseDto.setTotalAccruedInterest(BigDecimal.ZERO);
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(singleLoanAccuralResponseDto);
                }
        
    }


    @PostMapping(value = "/trigger-individual-loan-repayment", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<RepaymentProcessingResult>> triggerSingleLoanRepayment(@RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid SingleLoanRepaymentRequestDto singleLoanRepaymentRequestDto) {

                try {
                    List<RepaymentProcessingResult> repaymentProcessingResults = eodLoanRepaymentService.triggerIndividualLoanRepayment(singleLoanRepaymentRequestDto);
                    return ResponseEntity.ok(repaymentProcessingResults);
                } catch (Exception e) {
                    log.error("Error triggering individual loan repayment", e);
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
                }

    }

}