package com.bazaratech.seabaas.controller;

import static com.bazaratech.seabaas.util.Constants.*;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.response.EODResponseDto;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.model.AccuralRecordModel;
import com.bazaratech.seabaas.model.EODAccuralRecordModel;
import com.bazaratech.seabaas.model.EODRepaymentRecordModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.repository.EODAccuralRecordRepository;
import com.bazaratech.seabaas.repository.EODRepaymentRecordRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.OverdraftContractRepository;
import com.bazaratech.seabaas.services.AccuralRecordService;
import com.bazaratech.seabaas.services.EODInterestAccuralService;
import com.bazaratech.seabaas.services.EODLoanRepaymentService;
import com.bazaratech.seabaas.services.EODOverdraftService;
import com.bazaratech.seabaas.services.EODService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.data.domain.Page;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;

@Tag(name = "EOD", description = "End of day services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/EOD")
public class EODController {
    private final EODService eodService;
    private final AccuralRecordService accuralRecordService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final LoanRepository loanRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final EODLoanRepaymentService eodLoanRepaymentService;
    private final EODInterestAccuralService eodInterestAccuralService;
    private final EODAccuralRecordRepository eodAccuralRecordRepository;
    private final EODRepaymentRecordRepository eodRepaymentRecordRepository;
    private final OverdraftContractRepository overdraftContractRepository;
    private final EODOverdraftService eodOverdraftService;

    private final DelegatingSecurityContextAsyncTaskExecutor eodAsyncExecutor;

    

    public EODController(EODService eodService, RetrieveUserDetailsService retrieveUserDetailsService, AccuralRecordService accuralRecordService, LoanRepository loanRepository, 
    LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
    EODLoanRepaymentService eodLoanRepaymentService, EODInterestAccuralService eodInterestAccuralService, EODAccuralRecordRepository eodAccuralRecordRepository, EODRepaymentRecordRepository eodRepaymentRecordRepository,
                         DelegatingSecurityContextAsyncTaskExecutor eodAsyncExecutor, OverdraftContractRepository overdraftContractRepository) {
        this.eodService = eodService;
        this.accuralRecordService = accuralRecordService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.eodLoanRepaymentService = eodLoanRepaymentService;
        this.eodInterestAccuralService = eodInterestAccuralService;
        this.eodAccuralRecordRepository = eodAccuralRecordRepository;
        this.eodRepaymentRecordRepository = eodRepaymentRecordRepository;
        this.eodOverdraftService = null;
        this.eodAsyncExecutor = eodAsyncExecutor;
        this.overdraftContractRepository = overdraftContractRepository;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @PreAuthorize("hasAuthority('SUPER_ADMIN')")
    @PostMapping(value = "/run", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EODResponseDto> runEodSerivce(@RequestHeader("Authorization") String authorizationHeader, @RequestBody @Valid List<EODRunTriggerDto> eodRequestDto) {

       HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();


        Map<String, String> loanMap = new HashMap<>();

        EODRunTriggerDto eodRunTriggerLoanRepayment = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS))
                .findFirst().orElse(null);

        EODRunTriggerDto eodRunTriggerLoanAccural = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_CUSTOMER_LOAN_ACCURALS))
                .findFirst().orElse(null);

        EODRunTriggerDto eodRunTriggerOverdraftAccural = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_ACCURALS))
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

            eodService.runEODService(httpServletRequest, disbursedLoans, loansDueForRepayment, loanMap);
            eodInterestAccuralService.processInterestAccrualForDisbursedLoans(disbursedLoans, eodRunTriggerLoanAccural);
            eodLoanRepaymentService.processEODForDueRepayments(loansDueForRepayment, eodRunTriggerLoanRepayment);
            eodOverdraftService.overDraftEODActivites(activeOverdraftContracts, eodRunTriggerOverdraftAccural, eodRunTriggerOverdraftCapitalization);

        }, eodAsyncExecutor);

        EODResponseDto eodResponseDto = new EODResponseDto();
        eodResponseDto.setAccuralCount(disbursedLoansCount);
        eodResponseDto.setRepaymentCount(loansDueForRepaymentCount);
        eodResponseDto.setOverdraftCount(activeOverdraftContractsCount);
        eodResponseDto.setMessage("EOD Started");

        return ResponseEntity.ok(eodResponseDto);
        
    }

    @GetMapping(value = "/get-accural-records",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<EODAccuralRecordModel>> getAccuralRecords(
            HttpServletRequest httpServletRequest) {
        return ResponseEntity.ok(eodAccuralRecordRepository.findAll());
    }

    @GetMapping(value = "/get-repayment-records",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<EODRepaymentRecordModel>> getInterestRecords(
            HttpServletRequest httpServletRequest) {
        return ResponseEntity.ok(eodRepaymentRecordRepository.findAll());
    }

    @GetMapping(value = "/accural-transactions",produces = MediaType.APPLICATION_JSON_VALUE)
        public ResponseEntity<Page<AccuralRecordModel>> getAccuralsPerLoan(@RequestParam UUID loanId, 
                @RequestHeader("Authorization") String authorizationHeader,
                @RequestParam(name = "page", defaultValue = "0") int page,
                @RequestParam(name = "size", defaultValue = "50") int size) {
                return ResponseEntity.ok(accuralRecordService.getAccuralsPerLoan((CommonUtil.pageable(page,size)),loanId));
        }


}
