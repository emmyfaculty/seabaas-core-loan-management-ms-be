package com.bazaratech.seabaas.util;

import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;

import com.bazaratech.seabaas.client.account.opening.AccountOpeningRequestDto;
import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.client.user.DecodeDto;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.configs.PropConfigs;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.LoanResponseDto;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.model.LoanDisbursementModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
public class CommonUtil {

    public static final String INVALID_OR_EXPIRED_TOKEN = "Invalid or expired token";
    static LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();

    public static AccountingEntryDto findAccountingEntryByEventName(List<AccountingEntryDto> accountingEntries, final AccountEventEnum accountEvent) {
        Optional<AccountingEntryDto> accountingEntryDto = accountingEntries.stream()
                .filter(accountingEntry ->
                        accountingEntry.getAccountEvent().name().equalsIgnoreCase(accountEvent.name()))
                .findFirst();

        if (accountingEntryDto.isEmpty()) {
            throw new BadRequestException("Account Event 'Disbursement' is missing in the " +
                    " accountingEntries for the loan product");
        } else if (accountingEntryDto.get().getDebitLedger() == null || accountingEntryDto.get().getDebitLedger().getAccountNumber() == null) {
            throw new BadRequestException("Debit Ledger or Debit AccountNumber is missing in the " +
                    " accountingEntries for the loan product");
        }
        return accountingEntryDto.get();
    }
    public static double getNetPrincipleAfterEquityDeduction(LoanModel loan) {
        double principleAmount;
        if (loan.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING) && loan.getDisburseAmount() != null) {
            principleAmount = loan.getDisburseAmount().doubleValue();

        } else {
            principleAmount = loan.getPrincipal().doubleValue();
            if (loan.getEquityContribution() != null && loan.getEquityContribution().intValue() > 0) {
                principleAmount = loan.getPrincipal().doubleValue() - ((loan.getEquityContribution().doubleValue() / 100.00) * loan.getPrincipal().doubleValue());
            }
        }

        return principleAmount;
    }

    public static Pageable pageable(int page, int size){

        Sort sort = Sort.by("dateCreated").descending(); // Sort by DateCreated in descending order
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged(sort);
        } else {
            pageable = PageRequest.of(page,size, sort);
        }
        return pageable;
    }

    public static LoanModel updateGateKeeperFields(UserProfileDto userProfile, LoanModel loanModel){
        String branch = "HQ";
        if (!userProfile.getBranch_code().isEmpty()){
            branch = extractBranchCode(userProfile.getBranch_code().get(0));
        }

        String userFullName = String.format("%s %s", userProfile.getFirstname() == null ? "": userProfile.getFirstname(),
                userProfile.getLastname() == null ? "": userProfile.getLastname());
        loanModel.setCreatedById(userProfile.getId());
        loanModel.setCreatedBy(userFullName);
        loanModel.setLastModifiedBy(userFullName);
        loanModel.setLastModifiedById(userProfile.getId());
        loanModel.setLastModifiedDate(getCurrentTimestamp());
        loanModel.setDateCreated(getCurrentTimestamp());
        loanModel.setTenantId(userProfile.getTenant_id());
        loanModel.setInitiatorBranch(branch == null ? "HQ" : branch);

        return loanModel;
    }
    public static UserProfileDto getUserDetails(RetrieveUserDetailsService retrieveUserDetailsService, String token){
        DecodeDto decode = new DecodeDto();
        decode.setToken(token);

        return retrieveUserDetailsService.decodeTokenToUserDetails(decode,token);
    }
    public static String extractBranchCode(String jsonString) {
        String branchCode = "HQ";
        try {
            JsonObject jsonObject = new Gson().fromJson(jsonString, JsonObject.class);
            branchCode = jsonObject.get("code").getAsString();
        } catch (Exception e) {
           log.error("CommonUtil | extractBranchCode | Exception: "+e.getMessage());
        }
        return branchCode;
    }

    public static String extractBranchName(String jsonString) {
        String branchName = "HQ";
        try {
            JsonObject jsonObject = new Gson().fromJson(jsonString, JsonObject.class);

            branchName = jsonObject.get("name").getAsString();
        } catch (Exception e) {
            log.error("CommonUtil | extractBranchName | Exception: "+e.getMessage());
        }
        return branchName;
    }

    public static String retrieveToken(String authorizationHeader){
        String token = "token";
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            token = authorizationHeader.substring(7);
        }
        return token;
    }

    public static boolean hasAnyDueTranchDisbusement(LoanModel loan) {
        return (loan.getDisbursementTranches().stream().anyMatch(tranch ->
                (tranch.getScheduledDisbursementDate().toLocalDate().isEqual(LocalDate.now())) && tranch.getDisbursementStatus().equals(DisbursementStatusEnum.PENDING)));
    }

    public static LoanModel populateDisbursementTranches(LoanModel loanModel, RequestBodyWrapperDto request, UserProfileDto userProfile) {
        Integer maxPercent = 100;
        double disbursementAmount = CommonUtil.getNetPrincipleAfterEquityDeduction(loanModel);
        Collection<LoanDisbursementModel> disbursementModels = new ArrayList<>();
        if (loanModel.isTranchedDisbursementEnabled()) {
            disbursementModels = request.getLoan().getDisbursementTranches().stream()
                    .map((disbursementEntry) -> {
                        LoanDisbursementModel disbursement = new LoanDisbursementModel();
                        if (disbursementEntry.getTranchId() > 1 && (disbursementEntry.getScheduledDisbursementDate() == null || LocalDateTime.now().isAfter(disbursementEntry.getScheduledDisbursementDate().toLocalDateTime()))) {
                            log.error("LoanService | createLoan | Valid date must be specified for every trench disbursement entry specified. Date cannot be null or before the current date");
                            throw new BadRequestException("Valid date must be specified for every trench disbursement entry specified. Date cannot be null or before the current date!");
                        }
                        if (disbursementEntry.getTranchId() == 1 && loanModel.getDisburseMethod().equals(DisbursementMethodEnum.ON_APPROVAL)) {
                            disbursement.setScheduledDisbursementDate(null);
                        } else {
                            disbursement.setScheduledDisbursementDate(disbursementEntry.getScheduledDisbursementDate().toLocalDateTime());
                        }
                        Double amount = (disbursementEntry.getPercentage().intValue() / maxPercent.doubleValue()) * disbursementAmount;
                        disbursement.setDisburseMethod(loanModel.getDisburseMethod());
                        disbursement.setPercentage(disbursementEntry.getPercentage());
                        disbursement.setTranchId(disbursementEntry.getTranchId());
                        disbursement.setAmount(BigDecimal.valueOf(amount));
                        disbursement.setCreatedBy(userProfile.getUsername());
                        disbursement.setCreatedById(userProfile.getId());
                        disbursement.setDateCreated(LocalDateTime.now());
                        disbursement.setDisbursementStatus(DisbursementStatusEnum.PENDING);
                        disbursement.setLoanId(loanModel);
                        return disbursement;
                    }).collect(Collectors.toList());

            loanModel.setTranchedDisbursementEnabled(true);
        } else {
            LoanDisbursementModel disbursement = new LoanDisbursementModel();
            if (loanModel.getDisburseMethod().equals(DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)) {
                disbursement.setScheduledDisbursementDate(loanModel.getDisburseDate().toLocalDateTime());
            }
            if (loanModel.getEquityContribution() != null && loanModel.getEquityContribution().intValue() > 0) {
                Integer percent = maxPercent - loanModel.getEquityContribution().intValue();
                disbursement.setPercentage(percent);
            }
            disbursement.setDisburseMethod(loanModel.getDisburseMethod());
            disbursement.setAmount(BigDecimal.valueOf(disbursementAmount));
            disbursement.setTranchId(1); // default tranchId for normal corporate loan without tranches
            disbursement.setCreatedBy(userProfile.getUsername());
            disbursement.setCreatedById(userProfile.getId());
            disbursement.setDateCreated(LocalDateTime.now());
            disbursement.setDisbursementStatus(DisbursementStatusEnum.PENDING);
            disbursement.setLoanId(loanModel);
            disbursementModels.add(disbursement);
        }
        loanModel.setDisbursementTranches(disbursementModels);
        return loanModel;
    }

    public static boolean isCorporateLoan(LoanTypesEnum loanType){
        return loanType != null && loanType.equals(LoanTypesEnum.CORPORATE);
    }
    
    public static  LoanResponseBodyDto getLoanResponseBodyDto(LoanModel existingLoan) {
        loanResponse = new LoanResponseBodyDto();
        loanResponse.setLoan(convertModelToDto(existingLoan));
        loanResponse.setLoanAccount(existingLoan.getLoanAccount());
        loanResponse.setLoanId(existingLoan.getLoanId());
        loanResponse.setLoanStatus(existingLoan.getApplicationStage());
        loanResponse.setProductName(existingLoan.getProductName());
        loanResponse.setUpdatedOn(existingLoan.getLastModifiedDate());
        loanResponse.setReviewedBy(existingLoan.getReviewedBy());
        loanResponse.setLoanTypeId(existingLoan.getLoanTypeId());
        loanResponse.setLoanTypeName(existingLoan.getLoanTypeName());
        loanResponse.setCreatedBy(existingLoan.getCreatedBy());
        loanResponse.setIsDraft(existingLoan.getIsLoanDraft());
        loanResponse.setIsRecord(existingLoan.getIsLoanRecord());
        loanResponse.setIsRequest(existingLoan.getIsLoanRequest());
        loanResponse.setRecordStatus(existingLoan.getRequestStatus());
        return loanResponse;
    }
   
    public static LoanResponseDto fromEntity(LoanModel loanModel) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanModel, LoanResponseDto.class);
    }
   
    public static LoanResponseDto convertModelToDto(LoanModel loanModel) {
        return fromEntity(loanModel);
    }

    public static void recordSystemsAuditEvent(UserProfileDto userProfile, String eventName, UUID loanId, LoanActivityState eventType, HttpServletRequest httpServletRequest, SystemEventsAuditService systemEventsAuditService) {
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails("");
        systemEventsAuditModel.setActorId(userProfile.getId());
        systemEventsAuditModel.setActorUsername(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
        systemEventsAuditModel.setCreatedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditService.createEvent(systemEventsAuditModel);
    }

    public static BigDecimal getTotalNumberOfDays(Integer value, LoanTenorPeriod duration) {
        Duration durationObj;
        switch (duration) {
            case HOURS:
                durationObj = Duration.ofHours(value.longValue());
                break;
            case DAYS:
                return BigDecimal.valueOf(value.longValue());
            case WEEKS:
                durationObj = Duration.ofDays(value.longValue());
                break;
            case MONTHS:
                durationObj = Duration.ofDays(value.longValue() * 30);
                break;
            case YEARS:
                durationObj = Duration.ofDays(value.longValue() * 365);
                break;
            default:
                throw new BadRequestException("Invalid duration: " + duration);
        }

        return BigDecimal.valueOf(durationObj.toDays());
    }

    public static String generateUniqueLoanAccountNumber(LoanModel existingLoan, LoanRepository loanRepository) {
        while (true) {
            String loanAccountNumber = LoanAccountNumberGenerator
                    .generateLoanAccountNumber(existingLoan.getDateCreated(),
                            existingLoan.getCustomerId(),
                            existingLoan.getPrincipal(),
                            existingLoan.getCurrency(),
                            existingLoan.getProductId(), existingLoan.getLoanId());

            Optional<LoanModel> loanModelOptional = loanRepository.findByLoanAccount(loanAccountNumber);
            if (loanModelOptional.isEmpty()) {
                return loanAccountNumber; // Unique loan account number found
            }
            // If loan account number already exists, generate a new one and loop again
        }
    }
   
    public static AccountOpeningRequestDto formulateAccountOpeningRequest(LoanModel loanModel, PropConfigs propConfigs){
        AccountOpeningRequestDto accountOpeningRequestDto =  new AccountOpeningRequestDto();
        accountOpeningRequestDto.setAccountNo(loanModel.getLoanAccount());
        accountOpeningRequestDto.setAccountName(String.format("%s - %s",loanModel.getCustomerName(),loanModel.getLoanAccount()));
        accountOpeningRequestDto.setAccountDescription("LOAN ACCOUNT");
        accountOpeningRequestDto.setAccountType(propConfigs.getAccountType());
        accountOpeningRequestDto.setBranchCode(loanModel.getInitiatorBranch());
        accountOpeningRequestDto.setCurrencyCode(loanModel.getCurrency());
        accountOpeningRequestDto.setPostedBy(loanModel.getReviewedBy());
        accountOpeningRequestDto.setCreditBalanceUpdateFrequency(propConfigs.getCreditBalUpdateFreq());
        accountOpeningRequestDto.setDebitBalanceUpdateFrequency(propConfigs.getDebitBalUpdateFreq());
        accountOpeningRequestDto.setCreatedBy(loanModel.getCreatedBy());
        accountOpeningRequestDto.setApprovedBy(loanModel.getReviewedBy());
        accountOpeningRequestDto.setBranchCodeOfInitiator(loanModel.getInitiatorBranch());
        accountOpeningRequestDto.setBranchCodeOfApprover(loanModel.getReviewerBranch());
        accountOpeningRequestDto.setDateApproved(convertDateString(new Date().toString()));
        accountOpeningRequestDto.setMinBalance(Integer.parseInt(propConfigs.getMinBalance()));
        accountOpeningRequestDto.setMaxBalance(Integer.parseInt(propConfigs.getMaxBalance()));
        accountOpeningRequestDto.setMaxDailyCredit(Integer.parseInt(propConfigs.getMaxDailyCredit()));
        accountOpeningRequestDto.setMaxDailyDebit(Integer.parseInt(propConfigs.getMaxDailyDebit()));
        accountOpeningRequestDto.setMaxOneTimeDebit(Integer.parseInt(propConfigs.getMaxOneTimeDebit()));
        accountOpeningRequestDto.setTenantId(loanModel.getTenantId());
        accountOpeningRequestDto.setFreezeCode(propConfigs.getFreezeCode());
        accountOpeningRequestDto.setAccountCategory(Integer.parseInt(propConfigs.getAccountCategory()));

        return accountOpeningRequestDto;
    }
   
    public static String convertDateString(String dateString) {
        // Define the input date format
        DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss zzz yyyy", Locale.ENGLISH);

        // Parse the input string to LocalDateTime
        LocalDateTime dateTime = LocalDateTime.parse(dateString, inputFormatter);

        // Define the output format
        DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        // Format the LocalDateTime to the desired output format
        return dateTime.format(outputFormatter);
    }

    public static String prependBearerToAccessToken(String accessToken) {
        return "Bearer " + accessToken;
    }
}
