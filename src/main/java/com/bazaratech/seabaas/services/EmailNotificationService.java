package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.notificationTemplates.EmailNotificationSender;
import com.bazaratech.seabaas.client.user.RetrieveAllUsersByPermissionService;
import com.bazaratech.seabaas.client.user.RetrieveAllUsersByUserIdsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.request.EmailNotificationRequestDto;
import com.bazaratech.seabaas.dto.request.Personalization;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.EmailNotificationsRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.Constants;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
@Slf4j
public class EmailNotificationService {

    public static final String MESSAGE = "message";
    public static final String EMAIL_MEDIUM = "EMAIL";
    public final static String LOAN_APPROVE_REJECT_PERMISSION = "AUTHORIZE_BOOKING_RESTRUCTURING_REQUESTS_LIQUIDATION_WRITE_OFF_REQUESTS";
    private final ObjectMapper objectMapper;
    private final EmailNotificationSender emailNotificationSender;
    private final EmailNotificationsRepository emailNotificationsRepository;
    private final RetrieveAllUsersByPermissionService retrieveAllUsersByPermissionService;
    private final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final LoanRepaymentScheduleService repaymentScheduleService;
    private final InAppNotificationService inAppNotificationService;
    @Value("${notifications.email.templateCodes.loan-request-approved-template}")
    private String loanRequestApprovedTemplate;
    @Value("${notifications.email.templateCodes.loan-request-rejected-template}")
    private String loanRequestRejectedTemplate;
    @Value("${notifications.email.templateCodes.loan-disbursement-customer-template}")
    private String loanDisbursementCustomerTemplate;
    @Value("${notifications.email.templateCodes.new-loan-request-template}")
    private String newLoanRequestTemplate;
    @Value("${notifications.email.request-review-deadline}")
    private String responseDeadline;
    @Value("${notifications.email.templateCodes.loan-modified-template}")
    private String loanModifiedTemplate;
    private final ExecutorService executorService = new DelegatingSecurityContextExecutorService(Executors.newCachedThreadPool());

    @Autowired
    public EmailNotificationService(final ObjectMapper objectMapper, final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                    final EmailNotificationsRepository emailNotificationsRepository,
                                    final EmailNotificationSender emailNotificationSender,
                                    final InAppNotificationService inAppNotificationService,
                                    final LoanRepaymentScheduleService repaymentScheduleService,
                                    final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService,
                                    final RetrieveAllUsersByPermissionService retrieveAllUsersByPermissionService) {
        this.emailNotificationSender = emailNotificationSender;
        this.emailNotificationsRepository = emailNotificationsRepository;
        this.objectMapper = objectMapper;
        this.retrieveAllUsersByPermissionService = retrieveAllUsersByPermissionService;
        this.retrieveAllUsersByUserIdsService = retrieveAllUsersByUserIdsService;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.repaymentScheduleService = repaymentScheduleService;
        this.inAppNotificationService = inAppNotificationService;
    }

    private static LocalDateTime getNextNotificationDate(LoanTenorPeriod period, Integer number) {
        LocalDateTime nextDate;
        switch (period) {
            case HOURS:
                nextDate = LocalDateTime.now().plusHours(number);
                break;
            case DAYS:
                nextDate = LocalDateTime.now().plusDays(number);
                break;
            case WEEKS:
                nextDate = LocalDateTime.now().plusWeeks(number);
                break;
            case MONTHS:
                nextDate = LocalDateTime.now().plusMonths(number);
                break;
            case YEARS:
                nextDate = LocalDateTime.now().plusYears(number);
                break;
            default:
                throw new BadRequestException("Invalid duration: " + period);
        }
        return nextDate;
    }

    @Async("asyncTaskExecutor")
    public void sendEmailNotificationOnSuccessfulLoanApprovalAction(LoanModel loan) {

        log.info("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction |  sending loan approval notification emails for loan ID [{}]", loan.getLoanId());
        try {
            CompletableFuture.runAsync(() -> {
                        SecurityContext context = SecurityContextHolder.getContext();
                        SecurityContextHolder.setContext(context);

                        String accessToken = CommonUtil.getCurrentUserToken();
                        StringBuilder userIds = new StringBuilder().append(loan.getCreatedById()).append(",").append(loan.getReviewedById());
                        UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);

                        if (users != null && loan.getEmails() != null) {
                        List<LoanRepaymentScheduleModel> repaymentSchedules = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
                        BigDecimal totalRepaymentAmount = calculateTotalLoanRepaymentAmount(repaymentSchedules);

                        List<String> emails = new ArrayList<>();
                        try {
                            emails = objectMapper.readValue(loan.getEmails(), new TypeReference<List<String>>() {
                            });
                        } catch (JsonProcessingException e) {
                            log.error("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction | An error occurred: {}", e.getLocalizedMessage());
                        }

                        for (String email : emails) {
                            UserProfileDto customer = new UserProfileDto();
                            customer.setFirstname(loan.getCustomerName());
                            customer.setIs_staff(false);
                            customer.setEmail(email);
                            users[users.length] = customer;
                        }

                        if (totalRepaymentAmount.compareTo(BigDecimal.ZERO) > 0) {
                            for (UserProfileDto user : users) {
                                if (user.getEmail() != null) {
                                    JSONObject requestData = new JSONObject();
                                    requestData.put("bankStaffName", "");
                                    if (user.getIs_staff()) {
                                        requestData.put("bankStaffName", user.getFirstname() + " " + user.getLastname());
                                    }
                                    requestData.put("customerAccountNumber", loan.getDisburseAcct());
                                    requestData.put("customerAccountName", loan.getCustomerName());
                                    requestData.put("productName", loan.getProductName());
                                    requestData.put("loanAmount", String.valueOf(loan.getPrincipal()));
                                    requestData.put("totalAmount", totalRepaymentAmount);
                                    requestData.put("currencyCode", loan.getCurrency());
                                    requestData.put("transactionAmount", "");
                                    requestData.put("loanPeriod", loan.getTenorValue() + " " + loan.getTenorPeriod());
                                    requestData.put("rateByPercentage", String.valueOf(loan.getInterestRate()));
                                    requestData.put("status", loan.getStatus());
                                    requestData.put("initiatorName", loan.getCreatedBy());

                                    EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                                    emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                                    emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                                    emailNotificationRequestDto.setSubject("Loan Notification Notification");
                                    emailNotificationRequestDto.setRecipient(user.getEmail());
                                    emailNotificationRequestDto.setData(requestData.toMap());
                                    emailNotificationRequestDto.setTemplateCode(loanRequestApprovedTemplate);

                                    // send email notification
                                    ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                                    String errors = null;
                                    if (!response.getStatusCode().is2xxSuccessful()) {
                                        if (response.getBody().has(MESSAGE))
                                            errors = response.getBody().get(MESSAGE).asText();
                                    }

                                    for (UserProfileDto userProfileDto : users) {
                                        EmailNotification emailNotification = EmailNotification.builder()
                                                .recipientEmail(userProfileDto.getEmail())
                                                .data(requestData.toString())
                                                .errors(errors)
                                                .status(response.getStatusCode().is2xxSuccessful() ? EmailNotificationStatus.SENT : EmailNotificationStatus.RETRY)
                                                .notificationEventType(NotificationEventType.LOAN_APPROVAL_EVENT)
                                                .loanStatus(loan.getStatus())
                                                .loanId(loan)
                                                .retryCount(0)
                                                .lastSentDate(LocalDateTime.now())
                                                .createdBy(Constants.SYSTEM_NAME)
                                                .dateCreated(LocalDateTime.now())
                                                .build();
                                        emailNotificationsRepository.save(emailNotification);
                                    }
                                }
                            }
                        }
                        }
                    },executorService);
        }catch (Exception e){
            log.error("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction | An error occured: {}", e.getLocalizedMessage());
        }
    }

    @Async("asyncTaskExecutor")
    public void sendEmailNotificationUponLoanModification(LoanModel loan) {
        log.info("EmailNotificationService | sendEmailNotificationUponLoanModification |  sending email notification on loan ID [{}]", loan.getLoanId());
        try {
            CompletableFuture.runAsync(() -> {
                        SecurityContext context = SecurityContextHolder.getContext();
                        SecurityContextHolder.setContext(context);
                        String accessToken = context.getAuthentication().getCredentials().toString();
                        if (loan.getEmails() != null) {
                        List<UserProfileDto> users = new LinkedList<>();
                        List<String> emails = new ArrayList<>();
                        try {
                            emails = objectMapper.readValue(loan.getEmails(), new TypeReference<List<String>>() {});
                        } catch (JsonProcessingException e) {
                            log.error("EmailNotificationService | sendEmailNotificationUponLoanModification |  An error occurred: {}", e.getLocalizedMessage());
                        }
                        for (String email : emails) {
                            UserProfileDto customer = new UserProfileDto();
                            customer.setFirstname(loan.getCustomerName());
                            customer.setIs_staff(false);
                            customer.setEmail(email);
                            users.add(customer);
                        }

                        for (UserProfileDto user : users) {
                            if (user.getEmail() != null) {
                                JSONObject requestData = new JSONObject();
                                requestData.put("bankStaffName", "");
                                if (user.getIs_staff()) {
                                    requestData.put("bankStaffName", user.getFirstname() + " " + user.getLastname());
                                }
                                requestData.put("customerAccountNumber", loan.getDisburseAcct());
                                requestData.put("customerAccountName", loan.getCustomerName());
                                requestData.put("productName", loan.getProductName());
                                requestData.put("loanAmount", String.valueOf(loan.getPrincipal()));
                                requestData.put("currencyCode", loan.getCurrency());
                                requestData.put("transactionAmount", "");
                                requestData.put("loanPeriod", loan.getTenorValue() + " " + loan.getTenorPeriod());
                                requestData.put("rateByPercentage", String.valueOf(loan.getInterestRate()));
                                requestData.put("status", loan.getStatus());
                                requestData.put("initiatorName", loan.getCreatedBy());

                                EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                                emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                                emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                                emailNotificationRequestDto.setSubject("Loan Approval Notification -- No Action Required");
                                emailNotificationRequestDto.setRecipient(user.getEmail());
                                emailNotificationRequestDto.setData(requestData.toMap());
                                emailNotificationRequestDto.setTemplateCode(loanModifiedTemplate);

                                // send email notification
                                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                                String errors = null;
                                if (!response.getStatusCode().is2xxSuccessful()) {
                                    if (response.getBody().has(MESSAGE))
                                        errors = response.getBody().get(MESSAGE).asText();
                                }

                                EmailNotification emailNotification = EmailNotification.builder()
                                        .recipientEmail(emailNotificationRequestDto.getRecipient())
                                        .data(requestData.toString())
                                        .errors(errors)
                                        .status(response.getStatusCode().is2xxSuccessful() ? EmailNotificationStatus.SENT : EmailNotificationStatus.RETRY)
                                        .notificationEventType(NotificationEventType.LOAN_APPROVAL_EVENT)
                                        .loanStatus(loan.getStatus())
                                        .loanId(loan)
                                        .retryCount(0)
                                        .lastSentDate(LocalDateTime.now())
                                        .createdBy(Constants.SYSTEM_NAME)
                                        .dateCreated(LocalDateTime.now())
                                        .build();
                                emailNotificationsRepository.save(emailNotification);
                            }
                        }
                        }
                    },executorService);
        }catch (Exception e){
            log.error("EmailNotificationService | sendEmailNotificationUponLoanModification | An error occurred: {}", e.getLocalizedMessage());
        }
    }

    @Async("asyncTaskExecutor")
    public void sendEmailNotificationOnLoanRejectionAction(LoanRequestModel loanRequest) {
        try {
            CompletableFuture.runAsync(() -> {
                        SecurityContext context = SecurityContextHolder.getContext();
                        SecurityContextHolder.setContext(context);
                        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

                        String accessToken = CommonUtil.getCurrentUserToken();

                        log.info("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction |  sending rejection notification emails for loanRequest ID [{}]", loanRequest.getLoanId());
                        inAppNotificationService.reduceNotificationEventCount(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT, userProfile);
                        StringBuilder userIds = new StringBuilder().append(loanRequest.getCreatedById()).append(",").append(loanRequest.getReviewedById());
                        UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);

                        if (users != null && loanRequest.getEmails() != null) {
                        List<String> emails = new ArrayList<>();
                        try {
                            emails = objectMapper.readValue(loanRequest.getEmails(), new TypeReference<List<String>>() {});
                        } catch (JsonProcessingException e) {
                            log.error("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction |  An error occurred: {}", e.getLocalizedMessage());
                        }
                        /*
                        try {
                            emails = objectMapper.readValue(loanRequest.getEmails(), new TypeReference<>() {});
                        } catch (JsonProcessingException e) {
                            log.error("An error occurred: {}", e.getLocalizedMessage());
                        }

                         */


                        for (String email : emails) {
                            UserProfileDto customer = new UserProfileDto();
                            customer.setFirstname(loanRequest.getCustomerName());
                            customer.setIs_staff(false);
                            customer.setEmail(email);
                            users[users.length] = customer;
                        }

                        LoanRepaymentScheduleDto[] loanRequestRepaymentScheduleDtos = repaymentScheduleService.generateLoanRepaymentSchedule(loanRequest.getRequestId(),
                                true, false, false, false);

                        BigDecimal totalRepaymentPrincipleAmount = Arrays.stream(loanRequestRepaymentScheduleDtos)
                                .map(LoanRepaymentScheduleDto::getPrincipal)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                        BigDecimal totalRepaymentInterestAmount = Arrays.stream(loanRequestRepaymentScheduleDtos)
                                .map(LoanRepaymentScheduleDto::getInterest)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                        BigDecimal totalRepaymentAmount = totalRepaymentPrincipleAmount.add(totalRepaymentInterestAmount);

                        for (UserProfileDto user : users) {
                            if (user.getEmail() != null) {
                                JSONObject requestData = new JSONObject();
                                requestData.put("bankStaffName", "");
                                if (user.getIs_staff()) {
                                    requestData.put("bankStaffName", user.getFirstname() + " " + user.getLastname());
                                }
                                requestData.put("customerAccountNumber", loanRequest.getDisburseAcct());
                                requestData.put("customerAccountName", loanRequest.getCustomerName());
                                requestData.put("productName", loanRequest.getProductName());
                                requestData.put("loanAmount", String.valueOf(loanRequest.getPrincipal()));
                                requestData.put("totalAmount", totalRepaymentAmount);
                                requestData.put("currencyCode", loanRequest.getCurrency());
                                requestData.put("transactionAmount", "");
                                requestData.put("loanPeriod", loanRequest.getTenorValue() + " " + loanRequest.getTenorPeriod());
                                requestData.put("rateByPercentage", String.valueOf(loanRequest.getInterestRate()));
                                requestData.put("status", loanRequest.getStatus());
                                requestData.put("initiatorName", loanRequest.getCreatedBy());

                                EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                                emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                                emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                                emailNotificationRequestDto.setSubject("Loan Application Rejected -- No Action Required");
                                emailNotificationRequestDto.setRecipient(user.getEmail());
                                emailNotificationRequestDto.setData(requestData.toMap());
                                emailNotificationRequestDto.setTemplateCode(loanRequestRejectedTemplate);

                                // send email notification
                                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                                String errors = null;
                                if (!response.getStatusCode().is2xxSuccessful()) {
                                    if (response.getBody().has(MESSAGE))
                                        errors = response.getBody().get(MESSAGE).asText();
                                }

                                EmailNotification emailNotification = EmailNotification.builder()
                                        .recipientEmail(emailNotificationRequestDto.getRecipient())
                                        .data(requestData.toString())
                                        .errors(errors)
                                        .status(response.getStatusCode().is2xxSuccessful() ? EmailNotificationStatus.SENT : EmailNotificationStatus.RETRY)
                                        .notificationEventType(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT)
                                        .loanStatus(loanRequest.getStatus())
                                        .requestId(loanRequest)
                                        .retryCount(0)
                                        .lastSentDate(LocalDateTime.now())
                                        .createdBy(Constants.SYSTEM_NAME)
                                        .dateCreated(LocalDateTime.now())
                                        .build();
                                emailNotificationsRepository.save(emailNotification);
                            }
                        }
                        }
                    },executorService);
        }catch (Exception e){
            log.error("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction | An error occurred: {}", e.getLocalizedMessage());
        }
    }

    @Async("asyncTaskExecutor")
    public void sendLoanDisbursementEmailNotification(LoanModel loan, Double disbursedAmount) {

        log.info("EmailNotificationService | sendLoanDisbursementEmailNotification |  sending loan disbursement notification ....");
        try {
            CompletableFuture.runAsync(() -> {
                        SecurityContext context = SecurityContextHolder.getContext();
                        SecurityContextHolder.setContext(context);
                        if (loan.getEmails() == null) {
                            log.info("EmailNotificationService | sendLoanDisbursementEmailNotification | customer does not have an email address assigned...");
                        } else {
                            List<LoanRepaymentScheduleModel> repaymentSchedules = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
                            BigDecimal totalRepaymentAmount = calculateTotalLoanRepaymentAmount(repaymentSchedules);

                            if (totalRepaymentAmount.compareTo(BigDecimal.ZERO) > 0 && loan.getEmails() != null) {

                                JSONArray repaymentScheduleArray = new JSONArray();
                                repaymentSchedules.stream()
                                        .forEach(schedule -> {
                                            JSONObject repaymentSchedule = new JSONObject();
                                            repaymentSchedule.put("repaymentId", schedule.getId());
                                            repaymentSchedule.put("principleAmount", schedule.getPrincipal());
                                            repaymentSchedule.put("interestAmount", schedule.getInterest());
                                            repaymentScheduleArray.put(repaymentSchedule);
                                        });

                                List<Personalization> recipientEmails = new LinkedList<>();

                                List<String> emails = new ArrayList<>();
                                try {
                                    emails = objectMapper.readValue(loan.getEmails(), new TypeReference<List<String>>() {});
                                } catch (JsonProcessingException e) {
                                    log.error("EmailNotificationService | sendLoanDisbursementEmailNotification | An error occurred: {}", e.getLocalizedMessage());
                                }

                                for (String email : emails) {
                                    Personalization personalization = Personalization.builder()
                                            .name(loan.getCustomerName())
                                            .address(email)
                                            .build();
                                    recipientEmails.add(personalization);
                                }

                                JSONObject requestData = new JSONObject();
                                requestData.put("bankStaffName", loan.getReviewedBy());
                                requestData.put("customerAccountNumber", loan.getDisburseAcct());
                                requestData.put("customerAccountName", loan.getCustomerName());
                                requestData.put("productName", loan.getProductName());
                                requestData.put("currencyCode", loan.getCurrency());
                                requestData.put("loanAmount", disbursedAmount);
                                requestData.put("loanPeriod", loan.getTenorValue() + " " + loan.getTenorPeriod());
                                requestData.put("rateByPercentage", String.valueOf(loan.getInterestRate()));
                                requestData.put("totalAmount", totalRepaymentAmount);
                                requestData.put("status", loan.getStatus().name());
                                requestData.put("initiatorName", loan.getCreatedBy());
                                requestData.put("repaymentDates", repaymentScheduleArray);

                                EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                                emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                                emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                                emailNotificationRequestDto.setSubject("Loan Disbursement Notification -- No Action Required");
                                emailNotificationRequestDto.setData(requestData.toMap());
                                emailNotificationRequestDto.setTemplateCode(loanDisbursementCustomerTemplate);

                                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                                meta.setPersonalizations(recipientEmails);
                                emailNotificationRequestDto.setMeta(meta);

                                // send email notification
                                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                                String errors = null;
                                if (!response.getStatusCode().is2xxSuccessful()) {
                                    if (response.getBody().has(MESSAGE))
                                        errors = response.getBody().get(MESSAGE).asText();
                                }

                                for (Personalization person : recipientEmails) {
                                    EmailNotification emailNotification = EmailNotification.builder()
                                            .recipientEmail(person.getAddress())
                                            .data(requestData.toString())
                                            .errors(errors)
                                            .status(response.getStatusCode().is2xxSuccessful() ? EmailNotificationStatus.SENT : EmailNotificationStatus.RETRY)
                                            .notificationEventType(NotificationEventType.LOAN_DISBURSEMENT_EVENT)
                                            .loanStatus(loan.getStatus())
                                            .loanId(loan)
                                            .retryCount(0)
                                            .lastSentDate(LocalDateTime.now())
                                            .createdBy(Constants.SYSTEM_NAME)
                                            .dateCreated(LocalDateTime.now())
                                            .build();
                                    emailNotificationsRepository.save(emailNotification);
                                }
                            }
                        }
                    },executorService);
        }catch (Exception e){
            log.error("EmailNotificationService | sendLoanDisbursementEmailNotification | An error occurred: {}", e.getLocalizedMessage());
        }
    }

    @Async("asyncTaskExecutor")
    public void sendNewLoanRequestsEmailNotification(LoanRequestModel loanRequest) {
        log.info("EmailNotificationService | sendNewLoanRequestsEmailNotification |  sending notifications for new loan requests...");
        try {
            CompletableFuture.runAsync(() -> {
                        SecurityContext context = SecurityContextHolder.getContext();
                        SecurityContextHolder.setContext(context);
                        UserProfileDto[] users = fetchAllUsersByPermission(LOAN_APPROVE_REJECT_PERMISSION);

                        if (users != null) {
                        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
                        List<Personalization> recipientEmails = new LinkedList<>();
                        for (UserProfileDto user : users) {
                            Personalization personalization = Personalization.builder()
                                    .name(getUserFullName(user))
                                    .address(user.getEmail())
                                    .build();
                            recipientEmails.add(personalization);
                        }

                        if (recipientEmails != null) {
                            JSONObject requestData = new JSONObject();
                            requestData.put("nameOfUser", "");
                            requestData.put("deadlineResponse", responseDeadline);
                            requestData.put("initiatorName", loanRequest.getCreatedBy());

                            EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                            emailNotificationRequestDto.setTemplateCode(newLoanRequestTemplate);

                            emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                            emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                            emailNotificationRequestDto.setSubject("New Request Initiated -- Action Required");
                            emailNotificationRequestDto.setData(requestData.toMap());

                            EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                            meta.setPersonalizations(recipientEmails);
                            emailNotificationRequestDto.setMeta(meta);

                            // send email notification
                            ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                            String errors = null;
                            if (!response.getStatusCode().is2xxSuccessful()) {
                                if (response.getBody().has(MESSAGE))
                                    errors = response.getBody().get(MESSAGE).asText();
                            }

                            for (Personalization person : recipientEmails) {
                                EmailNotification emailNotification = EmailNotification.builder()
                                        .recipientEmail(person.getAddress())
                                        .data(requestData.toString())
                                        .errors(errors)
                                        .status(response.getStatusCode().is2xxSuccessful() ? EmailNotificationStatus.SENT : EmailNotificationStatus.RETRY)
                                        .notificationEventType(NotificationEventType.NEW_LOAN_REQUEST_EVENT)
                                        .loanStatus(loanRequest.getStatus())
                                        .requestId(loanRequest)
                                        .retryCount(0)
                                        .lastSentDate(LocalDateTime.now())
                                        .createdById(userProfileDto.getId())
                                        .createdBy(userProfileDto.getUsername())
                                        .dateCreated(LocalDateTime.now())
                                        .build();
                                emailNotificationsRepository.save(emailNotification);
                            }
                        }
                        }
                    },executorService);
        }catch (Exception e){
            log.error("EmailNotificationService | sendNewLoanRequestsEmailNotification | An error occurred: {}", e.getLocalizedMessage());
        }
    }


    private BigDecimal calculateTotalLoanRepaymentAmount(List<LoanRepaymentScheduleModel> repaymentSchedules) {
        BigDecimal totalPrincipleAmount = BigDecimal.ZERO;
        BigDecimal totalInterestAmount = BigDecimal.ZERO;
        if (!repaymentSchedules.isEmpty()) {
            totalPrincipleAmount = repaymentSchedules.stream()
                    .map(LoanRepaymentScheduleModel::getPrincipal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            totalInterestAmount = repaymentSchedules.stream()
                    .map(LoanRepaymentScheduleModel::getInterest)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        BigDecimal totalRepaymentAmount = totalPrincipleAmount.add(totalInterestAmount);
        return totalRepaymentAmount;
    }

    public String getUserFullName(UserProfileDto user) {
        if (user.getFirstname() != null && user.getLastname() != null) {
            return user.getFirstname() + " " + user.getLastname();
        }
        return user.getFirstname();
    }

    public UserProfileDto[] fetchAllUsersByPermission(final String userPermission) {
        String token = CommonUtil.getCurrentUserToken();
        log.info("fetchAllUsersByPermission | token: {}", token);
        UserProfileDto[] users = retrieveAllUsersByPermissionService.fetchAllUsersByPermission(userPermission, token);
        return users;
    }

}
