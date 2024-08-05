package com.bazaratech.seabaas.controller;

import static com.bazaratech.seabaas.util.Constants.*;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.response.EODResponseDto;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.model.AccuralRecordModel;
import com.bazaratech.seabaas.model.EODAccuralRecordModel;
import com.bazaratech.seabaas.model.EODRepaymentRecordModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.EODAccuralRecordRepository;
import com.bazaratech.seabaas.repository.EODRepaymentRecordRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.AccuralRecordService;
import com.bazaratech.seabaas.services.EODInterestAccuralService;
import com.bazaratech.seabaas.services.EODLoanRepaymentService;
import com.bazaratech.seabaas.services.EODService;
import com.bazaratech.seabaas.util.CommonUtil;

import com.google.common.util.concurrent.MoreExecutors;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;
import org.springframework.security.task.DelegatingSecurityContextTaskExecutor;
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

    //private ThreadPoolExecutor executor;

    //private ExecutorService executorService;
    

    public EODController(EODService eodService, RetrieveUserDetailsService retrieveUserDetailsService, AccuralRecordService accuralRecordService, LoanRepository loanRepository, 
    LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
    EODLoanRepaymentService eodLoanRepaymentService, EODInterestAccuralService eodInterestAccuralService, EODAccuralRecordRepository eodAccuralRecordRepository, EODRepaymentRecordRepository eodRepaymentRecordRepository) {
        this.eodService = eodService;
        this.accuralRecordService = accuralRecordService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.eodLoanRepaymentService = eodLoanRepaymentService;
        this.eodInterestAccuralService = eodInterestAccuralService;
        this.eodAccuralRecordRepository = eodAccuralRecordRepository;
        this.eodRepaymentRecordRepository = eodRepaymentRecordRepository;


        //executor = (ThreadPoolExecutor) Executors.newFixedThreadPool(5);
        //executorService = MoreExecutors.getExitingExecutorService(executor, 10000, TimeUnit.MILLISECONDS);
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @PostMapping(value = "/run", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EODResponseDto> runEodSerivce(@RequestHeader("Authorization") String authorizationHeader, @RequestBody @Valid List<EODRunTriggerDto> eodRequestDto) {

       // HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

       // String token = CommonUtil.retrieveToken(authorizationHeader);

        //CommonUtil.setSecurityContextDetails(retrieveUserDetailsService, token);

        String token = CommonUtil.retrieveToken(authorizationHeader);

        CommonUtil.setSecurityContextDetails(retrieveUserDetailsService, token);

        Map<String, String> loanMap = new HashMap<>();

        Optional<EODRunTriggerDto> eodRunTriggerLoanRepayment = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS))
                .findFirst();

        Optional<EODRunTriggerDto> eodRunTriggerLoanAccural = eodRequestDto.stream()
                .filter(eodTrigger ->
                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_CUSTOMER_LOAN_ACCURALS))
                .findFirst();


        List<LoanModel> disbursedLoans = loanRepository.findAllByStatus(LoanStatus.DISBURSED);
        List<LoanRepaymentScheduleModel> loansDueForRepayment = loanRepaymentScheduleRepository
                                .findAllUnpaidSchedules();

        //executorService.execute(() ->

        eodService.runEODService(httpServletRequest, disbursedLoans, loanMap);


        //executorService.execute(() ->

        eodLoanRepaymentService.processEODForDueRepayments(loansDueForRepayment, eodRunTriggerLoanRepayment.get());


       // executorService.execute(() ->
        eodInterestAccuralService.processInterestAccrualForDisbursedLoans(disbursedLoans, eodRunTriggerLoanAccural.get());



        EODResponseDto eodResponseDto = new EODResponseDto();
        eodResponseDto.setAccuralCount(disbursedLoans.size());
        eodResponseDto.setRepaymentCount(loansDueForRepayment.size());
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
