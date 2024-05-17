package com.bazaratech.seabaas.corporate.services;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.LoanLiquidationDto;
import com.bazaratech.seabaas.dto.response.LoanRepaymentScheduleResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LiquidationEvent;
import com.bazaratech.seabaas.enums.LiquidationStatus;
import com.bazaratech.seabaas.exceptions.LoanLiquidationException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanLiquidationModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanLiquidationRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class CorporateLoanLiquidationService {
    private final LoanRepository loanRepository;
    private final CorporateLoanRepaymentScheduleService loanRepaymentScheduleService;
    private final AccountRetrieverClient accountRetrieverClient;
    private final LoanLiquidationRepository loanLiquidationRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    LocalDateTime startTime = LocalDateTime.now();


    @Autowired
    public CorporateLoanLiquidationService(LoanRepository loanRepository, CorporateLoanRepaymentScheduleService loanRepaymentScheduleService,
                                           AccountRetrieverClient accountRetrieverClient, LoanLiquidationRepository loanLiquidationRepository,
                                           SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.accountRetrieverClient = accountRetrieverClient;
        this.loanLiquidationRepository = loanLiquidationRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
    }   
    

    public ResponseBodyWrapperDto<String> requestFullLoanLiquidation(LoanLiquidationDto loanLiquidationDto, UserProfileDto userProfileDto,
                                                                     String token, HttpServletRequest httpServletRequest) {

        Optional<LoanLiquidationModel>  loanLiquidationModel = loanLiquidationRepository
                .findByLoanIdAndStatusAndLiquidationEvent(loanLiquidationDto.getLoanId(), LiquidationStatus.PENDING_APPROVAL, LiquidationEvent.FULL_LIQUIDATION);

        if (loanLiquidationModel.isPresent()) {
            throw new LoanLiquidationException("A Full loan liquidation request for this loan is still pending approval", HttpStatus.BAD_REQUEST);
        }

        LoanModel loan = loanRepository.findById(loanLiquidationDto.getLoanId())
                .orElseThrow(() -> new NotFoundException(String.format("Loan with loanId: %s is not found.", loanLiquidationDto.getLoanId())));

        LoanRepaymentScheduleResponseDto loanRepaymentDetail = loanRepaymentScheduleService.generateLoanRepaymentDetails(loan);

        if (loanRepaymentDetail.getTotalOutstandingLoanAmount() == 0.0) {
            throw new LoanLiquidationException("Customer has no outstanding loan amount", HttpStatus.BAD_REQUEST);
        }

        //Validate that customer can pay off total Outstanding Amount
        validateThatCustomerCanLiquidateLoan(loan, loanRepaymentDetail);

        LoanLiquidationModel liquidationModel = buildLoanLiquidationModel(loan, loanRepaymentDetail, userProfileDto, loanLiquidationDto);
        loanLiquidationRepository.save(liquidationModel);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationDto)
                ,"",startTime,"Request-loan-full-liquidation");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Loan Liquidation Successful");
    }

    private void validateThatCustomerCanLiquidateLoan(LoanModel loan, LoanRepaymentScheduleResponseDto loanRepaymentDetail) {

        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                .fetchAccountDetails(loan.getRepaymentAcct());


        double clearedBalance = Optional.ofNullable(accountDetails.getBody())
                .map(body -> body.getValue().getClearedBalance())
                .orElseThrow(() -> new LoanLiquidationException("Invalid account balance", HttpStatus.BAD_REQUEST));

        if (clearedBalance < 1) {
            throw new LoanLiquidationException("Invalid account balance", HttpStatus.BAD_REQUEST);
        }

        double minBalance = Optional.ofNullable(accountDetails.getBody())
                .map(body -> body.getValue().getMinBalance())
                .orElse(0.0);

        double availableBalance = clearedBalance - minBalance;

        if (availableBalance < loanRepaymentDetail.getTotalOutstandingLoanAmount()) {
            throw new LoanLiquidationException("Customer has insufficient balance to liquidate loan", HttpStatus.BAD_REQUEST);
        }
    }

    private LoanLiquidationModel buildLoanLiquidationModel(LoanModel loanModel, LoanRepaymentScheduleResponseDto loanRepaymentDetail,
                                                           UserProfileDto userProfileDto, LoanLiquidationDto loanLiquidationDto) {

        String creatorFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LoanLiquidationModel loanLiquidationModel = new LoanLiquidationModel();
        loanLiquidationModel.setLoanId(loanModel.getLoanId());
        loanLiquidationModel.setLiquidationEvent(LiquidationEvent.FULL_LIQUIDATION);
        loanLiquidationModel.setCreatedBy(creatorFullName);
        loanLiquidationModel.setCreatedByUserId(userProfileDto.getId());
        loanLiquidationModel.setStatus(LiquidationStatus.PENDING_APPROVAL);
        loanLiquidationModel.setDateCreated(LocalDateTime.now());
        loanLiquidationModel.setPrincipal(loanModel.getPrincipal());
        loanLiquidationModel.setTotalPaidFees(BigDecimal.valueOf(loanRepaymentDetail.getTotalPaidFees()));
        loanLiquidationModel.setTotalPaidInterest(BigDecimal.valueOf(loanRepaymentDetail.getTotalPaidInterest()));
        loanLiquidationModel.setTotalPaidPrincipal(BigDecimal.valueOf(loanRepaymentDetail.getTotalPaidPrincipal()));
        loanLiquidationModel.setReason(loanLiquidationDto.getReason());
        loanLiquidationModel.setNotifyCustomer(loanLiquidationDto.isShouldNotifyCustomer());
        loanLiquidationModel.setTotalOutstandingLoanAmount(BigDecimal.valueOf(loanRepaymentDetail.getTotalOutstandingLoanAmount()));
        return loanLiquidationModel;
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
}
