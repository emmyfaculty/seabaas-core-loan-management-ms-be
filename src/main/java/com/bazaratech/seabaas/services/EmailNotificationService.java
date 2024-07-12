package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.notificationTemplates.EmailNotificationSender;
import com.bazaratech.seabaas.client.user.RetrieveAllUsersByPermissionService;
import com.bazaratech.seabaas.client.user.RetrieveAllUsersByUserIdsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.constants.Constants;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.request.EmailNotificationRequestDto;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.EmailNotificationsRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.math.BigDecimal;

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
    @Value("${notifications.email.sender.email}")
    private String senderEmail;
    @Value("${notifications.email.sender.name}")
    private String senderName;
    @Value("${notifications.email.schedule.interval}")
    private Integer interval;
    @Value("${notifications.email.schedule.sequence}")
    private LoanTenorPeriod sequence;
    @Value("${notifications.email.templateCodes.loan-request-approved}")
    private String loanRequestApprovedTemplate;
    @Value("${notifications.email.templateCodes.loan-request-rejected}")
    private String loanRequestRejectedTemplate;
    @Value("${notifications.email.templateCodes.loan-disbursement-customer}")
    private String loanDisbursementCustomerTemplate;
    @Value("${notifications.email.templateCodes.new-loan-request}")
    private String newLoanRequestTemplate;
    @Value("${notifications.email.response-deadline}")
    private String responseDeadline;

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

    @SneakyThrows
    @Async
    public void sendEmailNotificationOnSuccessfulLoanApprovalAction(LoanModel loan, final String accessToken) {

        log.info("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction |  sending loan approval notification emails for loan ID [{}]", loan.getLoanId());
        StringBuilder userIds = new StringBuilder().append(loan.getCreatedById()).append(",").append(loan.getReviewedById());
        List<UserProfileDto> users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);

        List<LoanRepaymentScheduleModel> repaymentSchedules = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
        BigDecimal totalRepaymentAmount = calculateTotalLoanRepaymentAmount(repaymentSchedules);

        UserProfileDto customer = new UserProfileDto();
        customer.setFirstname(loan.getCustomerName());
        customer.setIs_staff(false);
        customer.setEmail(loan.getEmail()); // TODO: pass customer's email
        users.add(customer);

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
                    emailNotificationRequestDto.setSubject("Loan Approval Notification -- No Action Required");
                    emailNotificationRequestDto.setRecipient(user.getEmail());
                    emailNotificationRequestDto.setData(requestData.toMap());

                    EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                    meta.setRecipients(Arrays.asList(user.getEmail()));
                    meta.setSender(EmailNotificationRequestDto.Meta.Sender.builder().email(senderEmail).name(senderName).build());
                    emailNotificationRequestDto.setMeta(meta);
                    emailNotificationRequestDto.setTemplateCode(loanRequestApprovedTemplate);

                    // send email notification
                    ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto, accessToken);
                    String errors = null;
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        if (response.getBody().has(MESSAGE))
                            errors = response.getBody().get(MESSAGE).asText();
                    }

                    EmailNotification emailNotification = EmailNotification.builder()
                            .recipientEmail(emailNotificationRequestDto.getRecipient())
                            .data(requestData.toString())
                            .nextSentDate(response.getStatusCode().is2xxSuccessful() ? null : getNextNotificationDate(sequence, interval))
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

    @SneakyThrows
    @Async
    public void sendEmailNotificationOnLoanRejectionAction(LoanRequestModel loanRequest, final String accessToken,
                                                           HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        log.info("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction |  sending rejection notification emails for loanRequest ID [{}]", loanRequest.getLoanId());
        inAppNotificationService.reduceNotificationEventCount(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT, userProfile);
        StringBuilder userIds = new StringBuilder().append(loanRequest.getCreatedById()).append(",").append(loanRequest.getReviewedById());
        List<UserProfileDto> users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);

        UserProfileDto customer = new UserProfileDto();
        customer.setFirstname(loanRequest.getCustomerName());
        customer.setIs_staff(false);
        customer.setEmail(loanRequest.getEmail());
        users.add(customer);

        LoanRepaymentScheduleDto[] loanRequestRepaymentScheduleDtos = repaymentScheduleService.generateLoanRepaymentSchedule(loanRequest.getRequestId(), accessToken,
                httpServletRequest, userProfile, true, false);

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

                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                meta.setRecipients(Arrays.asList(user.getEmail()));
                meta.setSender(EmailNotificationRequestDto.Meta.Sender.builder().email(senderEmail).name(senderName).build());
                emailNotificationRequestDto.setMeta(meta);
                emailNotificationRequestDto.setTemplateCode(loanRequestRejectedTemplate);

                // send email notification
                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto, accessToken);
                String errors = null;
                if (!response.getStatusCode().is2xxSuccessful()) {
                    if (response.getBody().has(MESSAGE))
                        errors = response.getBody().get(MESSAGE).asText();
                }

                EmailNotification emailNotification = EmailNotification.builder()
                        .recipientEmail(emailNotificationRequestDto.getRecipient())
                        .data(requestData.toString())
                        .nextSentDate(response.getStatusCode().is2xxSuccessful() ? null : getNextNotificationDate(sequence, interval))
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

    @SneakyThrows
    @Async
    public void sendLoanDisbursementEmailNotification(LoanModel loan, Double disbursedAmount, final String accessToken) {

        log.info("EmailNotificationService | sendLoanDisbursementEmailNotification |  sending loan disbursement notification ....");
        if (loan.getEmail() == null) {
            log.info("EmailNotificationService | sendLoanDisbursementEmailNotification | customer does not have an email address assigned...");
        } else {
            List<LoanRepaymentScheduleModel> repaymentSchedules = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
            BigDecimal totalRepaymentAmount = calculateTotalLoanRepaymentAmount(repaymentSchedules);

            if (totalRepaymentAmount.compareTo(BigDecimal.ZERO) > 0) {

                JSONArray repaymentScheduleArray = new JSONArray();
                repaymentSchedules.stream()
                        .forEach(schedule -> {
                            JSONObject repaymentSchedule = new JSONObject();
                            repaymentSchedule.put("repaymentId", schedule.getId());
                            repaymentSchedule.put("principleAmount", schedule.getPrincipal());
                            repaymentSchedule.put("interestAmount", schedule.getInterest());
                            repaymentScheduleArray.put(repaymentSchedule);
                        });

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
                emailNotificationRequestDto.setRecipient(loan.getEmail());
                emailNotificationRequestDto.setData(requestData.toMap());

                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                meta.setRecipients(Arrays.asList(loan.getEmail()));
                meta.setSender(EmailNotificationRequestDto.Meta.Sender.builder().email(senderEmail).name(senderName).build());
                emailNotificationRequestDto.setMeta(meta);
                emailNotificationRequestDto.setTemplateCode(loanDisbursementCustomerTemplate);

                // send email notification
                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto, accessToken);
                String errors = null;
                if (!response.getStatusCode().is2xxSuccessful()) {
                    if (response.getBody().has(MESSAGE))
                        errors = response.getBody().get(MESSAGE).asText();
                }

                EmailNotification emailNotification = EmailNotification.builder()
                        .recipientEmail(emailNotificationRequestDto.getRecipient())
                        .data(requestData.toString())
                        .nextSentDate(response.getStatusCode().is2xxSuccessful() ? null : getNextNotificationDate(sequence, interval))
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

    @SneakyThrows
    @Async
    public void sendNewLoanRequestsEmailNotification(LoanRequestModel loanRequest, final String accessToken) {
        log.info("EmailNotificationService | sendNewLoanRequestsEmailNotification |  sending notifications for new loan requests...");
        List<UserProfileDto> users = fetchAllUsersByPermission(LOAN_APPROVE_REJECT_PERMISSION, accessToken);

        for (UserProfileDto user : users) {

            if (!user.getEmail().isEmpty()) {
                JSONObject requestData = new JSONObject();
                requestData.put("nameOfUser", getUserFullName(user));
                requestData.put("deadlineResponse", responseDeadline);
                requestData.put("iniatiatorName", loanRequest.getCreatedBy());

                EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                emailNotificationRequestDto.setTemplateCode(newLoanRequestTemplate);

                emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                emailNotificationRequestDto.setSubject("New Request Initiated -- Action Required");
                emailNotificationRequestDto.setRecipient(user.getEmail());
                emailNotificationRequestDto.setData(requestData.toMap());

                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                meta.setRecipients(Arrays.asList(user.getEmail()));
                meta.setSender(EmailNotificationRequestDto.Meta.Sender.builder().email(senderEmail).name(senderName).build());
                emailNotificationRequestDto.setMeta(meta);

                // send email notification
                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto, accessToken);
                String errors = null;
                if (!response.getStatusCode().is2xxSuccessful()) {
                    if (response.getBody().has(MESSAGE))
                        errors = response.getBody().get(MESSAGE).asText();
                }

                EmailNotification emailNotification = EmailNotification.builder()
                        .recipientEmail(emailNotificationRequestDto.getRecipient())
                        .data(requestData.toString())
                        .nextSentDate(response.getStatusCode().is2xxSuccessful() ? null : getNextNotificationDate(sequence, interval))
                        .errors(errors)
                        .status(response.getStatusCode().is2xxSuccessful() ? EmailNotificationStatus.SENT : EmailNotificationStatus.RETRY)
                        .notificationEventType(NotificationEventType.NEW_LOAN_REQUEST_EVENT)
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

    public List<UserProfileDto> fetchAllUsersByPermission(final String userPermission, String accessToken) {
        List<UserProfileDto> users = retrieveAllUsersByPermissionService.fetchAllUsersByPermission(userPermission, accessToken);
        return users;
    }

}
