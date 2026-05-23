package co.peerless.seabaas.services;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.eod.ActivityLogging.EODActivityLoggingClient;
import co.peerless.seabaas.client.notificationTemplates.EmailNotificationSender;
import co.peerless.seabaas.client.user.RetrieveAllUsersByUserIdsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.LoanLiquidationNotificationDto;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.LoanRepaymentScheduleDto;
import co.peerless.seabaas.dto.request.EmailNotificationRequestDto;
import co.peerless.seabaas.dto.request.Personalization;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.dto.response.EmailNotificationResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.NotificationEventType;
import co.peerless.seabaas.model.lms.ChargeAndTaxModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanRestructuring;
import co.peerless.seabaas.repository.lms.EmailNotificationsRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.Constants;
import co.peerless.seabaas.util.InMemoryMultipartFile;
import co.peerless.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.json.JSONObject;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.containsValidEmail;

/**
 * Service class responsible for sending email notifications to customer and/or loan officers.
 * <p>
 * This service is responsible for composing and sending email notifications for various purposes
 * such as loan approvals, rejection, disbursement, imminent obligation reminders etc.
 * It abstracts the logic of email delivery from the rest of the application, ensuring that emails
 * are sent reliably with necessary content, template code, and recipients.
 * </p>
 **/
@Service
@Slf4j
public class EmailNotificationService {

    public static final String MESSAGE = "message";
    public static final String EMAIL_MEDIUM = "EMAIL";
    public static String LOAN_APPROVE_REJECT_PERMISSION = "AUTHORIZE_BOOKING_RESTRUCTURING_REQUESTS_LIQUIDATION_WRITE_OFF_REQUESTS";
    private final ObjectMapper objectMapper;
    private final EmailNotificationSender emailNotificationSender;
    private final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final LoanRepaymentScheduleServiceV1 repaymentScheduleService;
    private final InAppNotificationService inAppNotificationService;
    private final LoanRepository loanRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final CommonUtil commonUtil;
    private final EODActivityLoggingClient eodActivityLoggingClient;
    private final AuditLogPublisherService auditLogPublisherService;
    private final SystemsAuditUtil systemsAuditUtil;
    private final EmailNotificationsRepository emailNotificationsRepository;
    private final DocumentUploadClient documentUploadClient;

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
    @Value("${notifications.email.templateCodes.loan-restructure-template}")
    private String loanRestructureTemplate;
    @Value("${notifications.email.templateCodes.loan-full-liquidation-template}")
    private String fullLiquidationApprovedTemplate;

    @Value("${notifications.email-subject.loan-full-liquidation-template-subject}")
    private String fullLiquidationApprovedSubject;

    @Value("${notifications.email.internal-notification-email-address}")
    private String internalNotificationEmailAddress;

    @Value("${notifications.email.templateCodes.loan-part-liquidation-template}")
    private String partialLiquidationApprovedTemplate;

    @Value("${notifications.email.templateCodes.notice-of-downward-review-template}")
    private String noticeOfDownwardReviewTemplate;

    @Value("${notifications.email.templateCodes.notice-of-interest-rate-review-template}")
    private String noticeOfInterestRateReviewTemplate;

    @Value("${notifications.email.templateCodes.notice-of-interest-rate-review-reason}")
    private String noticeOfInterestRateReviewReason;

    @Value("${notifications.email-subject.loan-part-liquidation-template-subject}")
    private String partialLiquidationApprovedSubject;

    @Value("${notifications.email.templateCodes.debit-attestation-template}")
    private String debitAttestationTemplate;

    @Value("${notifications.email-subject.debit-attestation-template-subject}")
    private String debitAttestationSubject;
//
//    @Value("${notifications.email.templateCodes.annual-fee-charge-template}")
//    private String annualFeeChargeTemplate;
//
//    @Value("${notifications.email-subject.annual-fee-charge-template-subject}")
//    private String annualFeeChargeSubject;

    @Value("${notifications.email.templateCodes.confirmation-of-annual-fee-charge-template}")
    private String confirmationOfFeeChargeTemplate;

    @Value("${notifications.email-subject.confirmation-of-annual-fee-charge-template-subject}")
    private String confirmationOfFeeChargeSubject;

    @Value("${custom-email-notification}")
    private boolean customEmailNotification;


//    @Autowired
//    private LoggerUtil log;

    @Autowired
    public EmailNotificationService(final ObjectMapper objectMapper, final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                    final EmailNotificationSender emailNotificationSender,
                                    final InAppNotificationService inAppNotificationService,
                                    final LoanRepaymentScheduleServiceV1 repaymentScheduleService,
                                    final LoanRepository loanRepository,
                                    final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService,
                                    final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator,
                                    final EODActivityLoggingClient eodActivityLoggingClient,
                                    final AuditLogPublisherService auditLogPublisherService,
                                    final SystemsAuditUtil systemsAuditUtil,
                                    final EmailNotificationsRepository emailNotificationsRepository,
                                    CommonUtil commonUtil, DocumentUploadClient documentUploadClient) {

        this.emailNotificationSender = emailNotificationSender;
        this.objectMapper = objectMapper;
        this.retrieveAllUsersByUserIdsService = retrieveAllUsersByUserIdsService;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.repaymentScheduleService = repaymentScheduleService;
        this.inAppNotificationService = inAppNotificationService;
        this.commonUtil = commonUtil;
        this.documentUploadClient = documentUploadClient;
        this.eodActivityLoggingClient = eodActivityLoggingClient;
        this.loanOutstandingBalanceCalculator = loanOutstandingBalanceCalculator;
        this.loanRepository = loanRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.emailNotificationsRepository = emailNotificationsRepository;
    }

    @Async("asyncTaskExecutor")
    public void sendEmailNotificationOnSuccessfulLoanApprovalAction(LoanModel loan) {
        final String CLASS_NAME = "EmailNotificationService.sendEmailNotificationOnSuccessfulLoanApprovalAction";

        if (!Boolean.TRUE.equals(loan.getIsDisburseNotificationReq())) {
            log.info("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                    "Skipping the sending of email notification", loan.getCustomerName(), loan.getAcctNo(), loan.getLoanId());
            return;
        }
        log.info("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction |  sending loan approval notification emails for loan ID [{}]", loan.getLoanId());
        try {
            String accessToken = CommonUtil.getCurrentUserToken();
            StringBuilder userIds = new StringBuilder().append(loan.getCreatedById()).append(",").append(loan.getReviewedById());
            UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);
            log.info("{} | Retrieved related users for loanId={} | requestedUserIds={} | userCount={}",
                    CLASS_NAME, loan.getLoanId(), userIds, users == null ? 0 : users.length);
            List<Personalization> recipientEmails = new LinkedList<>();

            if (loan.getEmails() != null) {
                List<String> emails = new ArrayList<>();
                try {
                    emails = objectMapper.readValue(loan.getEmails(), new TypeReference<List<String>>() {
                    });
                } catch (JsonProcessingException e) {
                    log.error("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction | An error occurred: {}", e.getLocalizedMessage(), e);
                }

                for (String email : emails) {
                    Personalization personalization = Personalization.builder()
                            .name(loan.getCustomerName())
                            .address(email)
                            .build();
                    recipientEmails.add(personalization);
                }
            }
            if (users != null) {
                for (UserProfileDto userProfileDto : users) {
                    Personalization personalization = Personalization.builder()
                            .name(String.format("%s%S", userProfileDto.getFirstname(), userProfileDto.getLastname()))
                            .address(userProfileDto.getEmail())
                            .build();
                    recipientEmails.add(personalization);
                }
            }

            if (recipientEmails.isEmpty()) {
                log.info("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction | Email address(es) not found for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                        "Skipping the sending of email notification", loan.getCustomerName(), loan.getAcctNo(), loan.getLoanId());
            } else {
                LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan, true);
                BigDecimal totalLoanRepaymentAmount = loan.getPrincipal().add(loanOutstandingBalanceDto.getTotalFullTermInterest());
                if (!totalLoanRepaymentAmount.equals(BigDecimal.ZERO)) {
                    JSONObject requestData = new JSONObject();

                    requestData.put("customerAccountNumber", loan.getDisburseAcct());
                    requestData.put("customerAccountName", loan.getCustomerName());
                    requestData.put("productName", loan.getProductName());
                    requestData.put("loanAmount", String.valueOf(loan.getPrincipal()));
                    requestData.put("totalAmount", totalLoanRepaymentAmount);
                    requestData.put("currencyCode", loan.getCurrency());
                    requestData.put("transactionAmount", "");
                    requestData.put("loanPeriod", loan.getTenorValue() + " " + loan.getTenorPeriod());
                    requestData.put("rateByPercentage", String.valueOf(loan.getInterestRate()));
                    requestData.put("status", loan.getStatus());
                    requestData.put("initiatorName", loan.getCreatedBy());

                    EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                    emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                    emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                    emailNotificationRequestDto.setSubject(String.format("Loan %s Approved - No Action Required", loan.getLoanAccount()));
                    emailNotificationRequestDto.setData(requestData.toMap());
                    emailNotificationRequestDto.setTemplateCode(loanRequestApprovedTemplate);

                    EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                    meta.setPersonalizations(recipientEmails);
                    attachRepaymentScheduleIfPresent(meta, loan);
                    emailNotificationRequestDto.setMeta(meta);

                    logNotificationDispatch(CLASS_NAME, loan.getLoanId(), loanRequestApprovedTemplate,
                            emailNotificationRequestDto.getSubject(), recipientEmails, loan.getEmails());
                    ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                    String errors = null;
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        if (response.getBody().has(MESSAGE))
                            errors = response.getBody().get(MESSAGE).asText();
                    }
                    logNotificationResponse(CLASS_NAME, loan.getLoanId(), response, errors);

                    commonUtil.persistEmailNotifications(loan.getLoanId(), null, loan.getStatus(), recipientEmails, NotificationEventType.LOAN_APPROVAL_EVENT, requestData, response, errors);
                } else {
                    log.info("{} | Skipping approval notification because total repayment amount resolved to zero for loanId={}",
                            CLASS_NAME, loan.getLoanId());
                }
            }
        } catch (Exception e) {
            log.error("EmailNotificationService | sendEmailNotificationOnSuccessfulLoanApprovalAction | An error occured: {}", e.getLocalizedMessage(), e);
        }
    }

    @Async("asyncTaskExecutor")
    public void sendEmailNotificationUponLoanModification(LoanModel oldLoan, LoanModel newLoan,
                                                          BigDecimal totalRepaymentAmountForOldLoan,
                                                          BigDecimal totalRepaymentAmountForNewLoan) {
        final String CLASS_NAME = "EmailNotificationService.sendEmailNotificationUponLoanModification";

        if (!Boolean.TRUE.equals(newLoan.getIsDisburseNotificationReq())) {
            log.info("EmailNotificationService | sendEmailNotificationUponLoanModification | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                    "Skipping the sending of email notification", newLoan.getCustomerName(), newLoan.getAcctNo(), newLoan.getLoanId());
            return;
        }
        log.info("EmailNotificationService | sendEmailNotificationUponLoanModification |  sending email notification on loan ID [{}]", newLoan.getLoanId());
        try {
            Boolean loanAmountChanged = Boolean.FALSE;
            Boolean repaymentAmountChanged = Boolean.FALSE;
            Boolean loanTenorChanged = Boolean.FALSE;
            String accessToken = CommonUtil.getCurrentUserToken();
            StringBuilder userIds = new StringBuilder().append(oldLoan.getCreatedById()).append(",").append(oldLoan.getReviewedById());
            UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);
            log.info("{} | Retrieved related users for loanId={} | requestedUserIds={} | userCount={}",
                    CLASS_NAME, newLoan.getLoanId(), userIds, users == null ? 0 : users.length);
            List<Personalization> recipientEmails = new LinkedList<>();

            if (newLoan.getEmails() != null) {
                List<String> emails = new ArrayList<>();
                try {
                    emails = objectMapper.readValue(newLoan.getEmails(), new TypeReference<List<String>>() {
                    });
                } catch (JsonProcessingException e) {
                    log.error("EmailNotificationService | sendEmailNotificationUponLoanModification |  An error occurred: {}", e.getLocalizedMessage(), e);
                }

                for (String email : emails) {
                    Personalization personalization = Personalization.builder()
                            .name(newLoan.getCustomerName())
                            .address(email)
                            .build();
                    recipientEmails.add(personalization);
                }
            }

            if (users != null) {
                for (UserProfileDto userProfileDto : users) {
                    Personalization personalization = Personalization.builder()
                            .name(String.format("%s%S", userProfileDto.getFirstname(), userProfileDto.getLastname()))
                            .address(userProfileDto.getEmail())
                            .build();
                    recipientEmails.add(personalization);
                }
            }

            if (recipientEmails.isEmpty()) {
                log.info("EmailNotificationService | sendEmailNotificationUponLoanModification | Email address(es) not found for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                        "Skipping the sending of email notification", newLoan.getCustomerName(), newLoan.getAcctNo(), newLoan.getLoanId());
            } else {
                JSONObject requestData = new JSONObject();
                requestData.put("customerAccountNumber", newLoan.getDisburseAcct());
                requestData.put("customerAccountName", newLoan.getCustomerName());
                requestData.put("productName", newLoan.getProductName());
                requestData.put("oldLoanAmount", String.valueOf(oldLoan.getPrincipal()));

                if (!oldLoan.getPrincipal().equals(newLoan.getPrincipal())) {
                    requestData.put("newLoanAmount", String.valueOf(newLoan.getPrincipal()));
                    loanAmountChanged = Boolean.TRUE;
                }
                requestData.put("oldLoanTenorPeriod", oldLoan.getTenorValue() + " " + oldLoan.getTenorPeriod());
                if (!oldLoan.getTenorValue().equals(newLoan.getTenorValue()) &&
                        !oldLoan.getTenorPeriod().equals(newLoan.getTenorPeriod())) {
                    requestData.put("newLoanTenorPeriod", newLoan.getTenorValue() + " " + newLoan.getTenorPeriod());
                    loanTenorChanged = Boolean.TRUE;
                }
                requestData.put("oldTotalRepaymentAmount", totalRepaymentAmountForOldLoan);
                if (!totalRepaymentAmountForNewLoan.equals(totalRepaymentAmountForOldLoan)) {
                    requestData.put("newTotalRepaymentAmount", totalRepaymentAmountForNewLoan);
                    repaymentAmountChanged = Boolean.TRUE;
                }

                requestData.put("bothLoanAmount", loanAmountChanged);
                requestData.put("bothTotalRepaymentAmount", repaymentAmountChanged);
                requestData.put("bothLoanTenorPeriod", loanTenorChanged);
                requestData.put("currencyCode", newLoan.getCurrency());
                requestData.put("rateByPercentage", String.valueOf(newLoan.getInterestRate()));

                EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                emailNotificationRequestDto.setSubject("Loan Modification Notification -- No Action Required");
                emailNotificationRequestDto.setData(requestData.toMap());
                emailNotificationRequestDto.setTemplateCode(loanModifiedTemplate);

                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                meta.setPersonalizations(recipientEmails);
                attachRepaymentScheduleIfPresent(meta, newLoan);
                emailNotificationRequestDto.setMeta(meta);

                logNotificationDispatch(CLASS_NAME, newLoan.getLoanId(), loanModifiedTemplate,
                        emailNotificationRequestDto.getSubject(), recipientEmails, newLoan.getEmails());
                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                String errors = null;
                if (!response.getStatusCode().is2xxSuccessful()) {
                    if (response.getBody().has(MESSAGE))
                        errors = response.getBody().get(MESSAGE).asText();
                }
                logNotificationResponse(CLASS_NAME, newLoan.getLoanId(), response, errors);

                commonUtil.persistEmailNotifications(newLoan.getLoanId(), null, newLoan.getStatus(), recipientEmails, NotificationEventType.LOAN_MODIFICATION_EVENT, requestData, response, errors);
            }
        } catch (Exception e) {
            log.error("EmailNotificationService | sendEmailNotificationUponLoanModification | An error occurred: {}", e.getLocalizedMessage(), e);
        }
    }

    @Async("asyncTaskExecutor")
    public void sendInterestRateReviewNotification(LoanModel oldLoan, LoanModel newLoan) {
        final String CLASS_NAME = "EmailNotificationService.sendInterestRateReviewNotification";
        if (!Boolean.TRUE.equals(oldLoan.getIsDisburseNotificationReq())) {
            log.info("EmailNotificationService | sendInterestRateReviewNotification | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                    "Skipping the sending of email notification", oldLoan.getCustomerName(), oldLoan.getAcctNo(), newLoan.getLoanId());
            return;
        }
        if (customEmailNotification) {
            if (!Boolean.TRUE.equals(newLoan.getIsDisburseNotificationReq())) {
                log.info("EmailNotificationService | sendInterestRateReviewNotification | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}] Skipping sending notification",
                        newLoan.getCustomerName(), newLoan.getAcctNo(), newLoan.getLoanId());
                return;
            }

            if (oldLoan.getInterestRate() == null || newLoan.getInterestRate() == null) {
                log.info("EmailNotificationService | sendInterestRateReviewNotification | Old or new interest rate is null for loanId={}. Skipping notification",
                        newLoan.getLoanId());
                return;
            }

            if (oldLoan.getInterestRate().compareTo(newLoan.getInterestRate()) == 0) {
                log.info("EmailNotificationService | sendInterestRateReviewNotification | Interest rate did not change for loanId={}. Skipping notification",
                        newLoan.getLoanId());
                return;
            }

            log.info("EmailNotificationService | sendInterestRateReviewNotification | Sending interest rate review notification for loanId={}",
                    newLoan.getLoanId());

            try {
                String accessToken = CommonUtil.getCurrentUserToken();
                String userIds = oldLoan.getCreatedById() + "," + oldLoan.getReviewedById();
                UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds, accessToken);
                log.info("{} | Retrieved related users for loanId={} | requestedUserIds={} | userCount={}",
                        CLASS_NAME, newLoan.getLoanId(), userIds, users == null ? 0 : users.length);

                List<Personalization> recipientEmails = new LinkedList<>();

                if (newLoan.getEmails() != null) {
                    try {
                        List<String> emails = objectMapper.readValue(newLoan.getEmails(), new TypeReference<List<String>>() {
                        });
                        for (String email : emails) {
                            recipientEmails.add(Personalization.builder()
                                    .name(newLoan.getCustomerName())
                                    .address(email)
                                    .build());
                        }
                    } catch (JsonProcessingException e) {
                        log.error("EmailNotificationService | sendInterestRateReviewNotification | Error parsing customer emails", e);
                    }
                }

                if (users != null) {
                    for (UserProfileDto userProfileDto : users) {
                        recipientEmails.add(Personalization.builder()
                                .name(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()))
                                .address(userProfileDto.getEmail())
                                .build());
                    }
                }

                if (recipientEmails.isEmpty()) {
                    log.info("EmailNotificationService | sendInterestRateReviewNotification | No recipients found for loanId={}",
                            newLoan.getLoanId());
                    return;
                }

                Optional<LoanRepaymentScheduleModel> firstRepaymentScheduleOptional =
                        loanRepaymentScheduleRepository.findFirstByLoanIdAndIsDeletedFalseOrderByDueDateAsc(newLoan.getLoanId());

                LocalDate firstRepaymentDate = firstRepaymentScheduleOptional
                        .map(LoanRepaymentScheduleModel::getDueDate)
                        .orElse(null);

                boolean isDownwardReview = newLoan.getInterestRate().compareTo(oldLoan.getInterestRate()) < 0;

                String templateCode = isDownwardReview
                        ? noticeOfDownwardReviewTemplate
                        : noticeOfInterestRateReviewTemplate;

                String subject = "Notice of Interest Rate Review";

                JSONObject requestData = new JSONObject();
                requestData.put("name", newLoan.getCustomerName());
                requestData.put("reviewReason", noticeOfInterestRateReviewReason);
                requestData.put("facilityType", newLoan.getProductName());
                requestData.put("facilityAmount", CommonUtil.totalAmountFormat(newLoan.getPrincipal()));
                requestData.put("currentRate", CommonUtil.totalAmountFormat(oldLoan.getInterestRate()));
                requestData.put("revisedRate", CommonUtil.totalAmountFormat(newLoan.getInterestRate()));
                requestData.put("contactDetails", oldLoan.getRelationshipOfficerEmail() != null ? oldLoan.getRelationshipOfficerEmail() : "");
                requestData.put("effectiveDate", firstRepaymentDate != null ? String.valueOf(firstRepaymentDate) : "");

                EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                emailNotificationRequestDto.setSubject(subject);
                emailNotificationRequestDto.setData(requestData.toMap());
                emailNotificationRequestDto.setTemplateCode(templateCode);

                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                meta.setPersonalizations(recipientEmails);
                attachRepaymentScheduleIfPresent(meta, newLoan);
                emailNotificationRequestDto.setMeta(meta);

                try {
                    log.info("LOAN INTEREST RATE REQUEST PAYLOAD: {}", objectMapper.writeValueAsString(emailNotificationRequestDto));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(e);
                }

                logNotificationDispatch(CLASS_NAME, newLoan.getLoanId(), templateCode,
                        emailNotificationRequestDto.getSubject(), recipientEmails, newLoan.getEmails());
                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);

                try {
                    log.info("LOAN INTEREST RATE RESPONSE PAYLOAD: {}", objectMapper.writeValueAsString(response));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(e);
                }

                String errors = null;
                if (response != null && !response.getStatusCode().is2xxSuccessful()) {
                    if (response.getBody() != null && response.getBody().has(MESSAGE)) {
                        errors = response.getBody().get(MESSAGE).asText();
                    }
                }
                logNotificationResponse(CLASS_NAME, newLoan.getLoanId(), response, errors);

                NotificationEventType eventType = isDownwardReview
                        ? NotificationEventType.DOWNWARD_INTEREST_RATE_REVIEW_EVENT
                        : NotificationEventType.UPWARD_INTEREST_RATE_REVIEW_EVENT;

                commonUtil.persistEmailNotifications(
                        newLoan.getLoanId(),
                        null,
                        newLoan.getStatus(),
                        recipientEmails,
                        eventType,
                        requestData,
                        response,
                        errors
                );
            } catch (Exception e) {
                log.error("EmailNotificationService | sendInterestRateReviewNotification | An error occurred", e);
            }
        } else {
            log.info("No custom template for interest rate change");
        }
    }

    @Async("asyncTaskExecutor")
    public void sendEmailNotificationUponLoanRestructuring(LoanRestructuring loanRestructuring, LoanModel oldLoan, UUID newLoanId) {
        final String CLASS_NAME = "EmailNotificationService.sendEmailNotificationUponLoanRestructuring";

        if (!Boolean.TRUE.equals(oldLoan.getIsDisburseNotificationReq())) {
            log.info("EmailNotificationService | sendEmailNotificationUponLoanRestructuring | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                    "Skipping the sending of email notification", oldLoan.getCustomerName(), oldLoan.getAcctNo(), newLoanId);
            return;
        }
        log.info("EmailNotificationService | sendEmailNotificationUponLoanRestructuring |  sending email notification for loan ID [{}]", newLoanId);
        try {
            Boolean repaymentAmountChanged = Boolean.FALSE;
            Boolean loanTenorChanged = Boolean.FALSE;
            String accessToken = CommonUtil.getCurrentUserToken();

            StringBuilder userIds = new StringBuilder().append(oldLoan.getCreatedById()).append(",").append(oldLoan.getReviewedById());
            UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);
            log.info("{} | Retrieved related users for newLoanId={} | requestedUserIds={} | userCount={}",
                    CLASS_NAME, newLoanId, userIds, users == null ? 0 : users.length);
            List<Personalization> recipientEmails = new LinkedList<>();
            if (oldLoan.getEmails() != null) {
                List<String> emails = new ArrayList<>();
                try {
                    emails = objectMapper.readValue(oldLoan.getEmails(), new TypeReference<List<String>>() {
                    });
                } catch (JsonProcessingException e) {
                    log.error("EmailNotificationService | sendEmailNotificationUponLoanRestructuring |  An error occurred: {}", e.getLocalizedMessage(), e);
                }

                for (String email : emails) {
                    Personalization personalization = Personalization.builder()
                            .name(oldLoan.getCustomerName())
                            .address(email)
                            .build();
                    recipientEmails.add(personalization);
                }
            }

            if (users != null) {
                for (UserProfileDto userProfileDto : users) {
                    Personalization personalization = Personalization.builder()
                            .name(String.format("%s%S", userProfileDto.getFirstname(), userProfileDto.getLastname()))
                            .address(userProfileDto.getEmail())
                            .build();
                    recipientEmails.add(personalization);
                }
            }

            Optional<LoanRepaymentScheduleModel> firstRepaymentScheduleOptional =
                    loanRepaymentScheduleRepository.findFirstByLoanIdAndIsDeletedFalseOrderByDueDateAsc(newLoanId);
            log.info("{} | Resolved first repayment schedule for newLoanId={} | schedulePresent={}",
                    CLASS_NAME, newLoanId, firstRepaymentScheduleOptional.isPresent());

            LocalDate firstRepaymentDate = firstRepaymentScheduleOptional
                    .map(LoanRepaymentScheduleModel::getDueDate)
                    .orElse(null);

            if (recipientEmails.isEmpty()) {
                log.info("EmailNotificationService | sendEmailNotificationUponLoanRestructuring | Email address(es) not found for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                        "Skipping the sending of email notification", oldLoan.getCustomerName(), oldLoan.getAcctNo(), oldLoan.getLoanId());
            } else {
                Optional<LoanModel> newLoanOptional = loanRepository.findByLoanId(newLoanId);
                if (newLoanOptional.isEmpty()) {
                    log.info("EmailNotificationService | sendEmailNotificationUponLoanRestructuring | Loan with loanId {} not found. Skipping sending of email notification for loan restructuring..", newLoanId);
                    return;
                }

                LoanOutstandingBalanceDto newLoanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(newLoanOptional.get(), true);
                LoanOutstandingBalanceDto oldLoanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan, true);
                LocalDate currentDate = oldLoan.getDateCreated()
                        .toLocalDateTime()
                        .toLocalDate();
                JSONObject requestData = new JSONObject();
                requestData.put("accountNumber", oldLoan.getAcctNo());
                requestData.put("customerName", oldLoan.getCustomerName());
                requestData.put("currentDate", currentDate.toString());
                requestData.put("facilityType", oldLoan.getProductName());
                requestData.put("interestRate", String.valueOf(loanRestructuring.getNewInterestRate()));
                requestData.put("repaymentFrequency", String.valueOf(loanRestructuring.getRepaymentFrequency()));
                requestData.put("firstRepaymentDate", firstRepaymentDate != null ? String.valueOf(firstRepaymentDate) : "");

                if (!loanRestructuring.getOldTenorValue().equals(loanRestructuring.getNewTenorValue()) &&
                        !loanRestructuring.getOldTenorPeriod().equals(loanRestructuring.getNewTenorPeriod())) {
                    requestData.put("tenor", loanRestructuring.getNewTenorValue() + " " + loanRestructuring.getNewTenorPeriod());
                    loanTenorChanged = Boolean.TRUE;
                } else {
                    requestData.put("tenor", "N/A");
                }

                requestData.put("approvedPrinciple", String.valueOf(loanRestructuring.getOldPrincipal()));
                requestData.put("newPrinciple", String.valueOf(loanRestructuring.getNewPrincipal()));

                requestData.put("oldLoanTenorPeriod", loanRestructuring.getOldTenorValue() + " " + loanRestructuring.getOldTenorPeriod());

                BigDecimal totalRepaymentAmountForOldLoan = oldLoan.getPrincipal().add(oldLoanOutstandingBalanceDto.getTotalFullTermInterest());
                BigDecimal totalRepaymentAmountForNewLoan = newLoanOptional.get().getPrincipal().add(newLoanOutstandingBalanceDto.getTotalFullTermInterest());
                requestData.put("oldTotalRepaymentAmount", String.valueOf(totalRepaymentAmountForOldLoan));
                if (!totalRepaymentAmountForNewLoan.equals(totalRepaymentAmountForOldLoan)) {
                    requestData.put("newTotalRepaymentAmount", String.valueOf(totalRepaymentAmountForNewLoan));
                    repaymentAmountChanged = Boolean.TRUE;
                }

                EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                emailNotificationRequestDto.setSubject("Loan Restructuring Notification -- No Action Required");
                emailNotificationRequestDto.setData(requestData.toMap());
                emailNotificationRequestDto.setTemplateCode(loanRestructureTemplate);
                emailNotificationRequestDto.setRecipient(oldLoan.getEmails());

                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                meta.setPersonalizations(recipientEmails);
                attachRepaymentScheduleIfPresent(meta, newLoanOptional.get());
                emailNotificationRequestDto.setMeta(meta);

                log.info("Recipient Email: {}", oldLoan.getEmails());
                try {
                    log.info("LOAN RESTRUCTURING REQUEST PAYLOAD: {}", objectMapper.writeValueAsString(emailNotificationRequestDto));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(e);
                }
                logNotificationDispatch(CLASS_NAME, newLoanId, loanRestructureTemplate,
                        emailNotificationRequestDto.getSubject(), recipientEmails, oldLoan.getEmails());
                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                try {
                    log.info("LOAN RESTRUCTURING RESPONSE PAYLOAD: {}", objectMapper.writeValueAsString(response));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(e);
                }

                String errors = null;
                if (!response.getStatusCode().is2xxSuccessful()) {
                    if (response.getBody().has(MESSAGE))
                        errors = response.getBody().get(MESSAGE).asText();
                }
                logNotificationResponse(CLASS_NAME, newLoanId, response, errors);

                commonUtil.persistEmailNotifications(oldLoan.getLoanId(), null, oldLoan.getStatus(), recipientEmails, NotificationEventType.LOAN_RESTRUCTURING_EVENT, requestData, response, errors);
            }
        } catch (Exception e) {
            log.error("EmailNotificationService | sendEmailNotificationUponLoanRestructuring | An error occurred: {}", e.getLocalizedMessage(), e);
        }
    }

    @Async("asyncTaskExecutor")
    public void sendEmailNotificationOnLoanRejectionAction(LoanRequestModel loanRequest) {
        final String CLASS_NAME = "EmailNotificationService.sendEmailNotificationOnLoanRejectionAction";

        if (!Boolean.TRUE.equals(loanRequest.getIsDisburseNotificationReq())) {
            log.info("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                    "Skipping the sending of email notification", loanRequest.getCustomerName(), loanRequest.getAcctNo(), loanRequest.getRequestId());
            return;
        }
        try {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

            String accessToken = CommonUtil.getCurrentUserToken();

            log.info("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction |  sending rejection notification emails for loanRequest ID [{}]", loanRequest.getLoanId());
            inAppNotificationService.reduceNotificationEventCount(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT, userProfile);
            StringBuilder userIds = new StringBuilder().append(loanRequest.getCreatedById()).append(",").append(loanRequest.getReviewedById());
            UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);
            log.info("{} | Retrieved related users for requestId={} | requestedUserIds={} | userCount={}",
                    CLASS_NAME, loanRequest.getRequestId(), userIds, users == null ? 0 : users.length);

            List<Personalization> recipientEmails = new LinkedList<>();
            if (loanRequest.getEmails() != null) {

                List<String> emails = new ArrayList<>();
                try {
                    emails = objectMapper.readValue(loanRequest.getEmails(), new TypeReference<List<String>>() {
                    });
                } catch (JsonProcessingException e) {
                    log.error("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction |  An error occurred: {}", e.getLocalizedMessage(), e);
                }

                for (String email : emails) {
                    Personalization personalization = Personalization.builder()
                            .name(loanRequest.getCustomerName())
                            .address(email)
                            .build();
                    recipientEmails.add(personalization);
                }
            }
            if (users != null) {
                for (UserProfileDto userProfileDto : users) {
                    Personalization personalization = Personalization.builder()
                            .name(String.format("%s%S", userProfileDto.getFirstname(), userProfileDto.getLastname()))
                            .address(userProfileDto.getEmail())
                            .build();
                    recipientEmails.add(personalization);
                }
            }

            if (recipientEmails.isEmpty()) {
                log.info("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction | Email address(es) not found for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                        "Skipping the sending of email notification", loanRequest.getCustomerName(), loanRequest.getAcctNo(), loanRequest.getRequestId());
            } else {
                List<LoanRepaymentScheduleDto> repaymentSchedule = repaymentScheduleService.generateLoanRepaymentSchedule(loanRequest.getRequestId(),
                        true, false, false, false);
                BigDecimal fullTermInterest = BigDecimal.ZERO;
                for (LoanRepaymentScheduleDto schedule : repaymentSchedule) {
                    fullTermInterest.add(schedule.getInterest() == null ? BigDecimal.ZERO : schedule.getInterest());
                }

                BigDecimal totalLoanRepaymentAmount = loanRequest.getPrincipal().add(fullTermInterest);
                if (!totalLoanRepaymentAmount.equals(BigDecimal.ZERO)) {
                    JSONObject requestData = new JSONObject();

                    requestData.put("customerAccountNumber", loanRequest.getDisburseAcct());
                    requestData.put("customerAccountName", loanRequest.getCustomerName());
                    requestData.put("productName", loanRequest.getProductName());
                    requestData.put("loanAmount", String.valueOf(loanRequest.getPrincipal()));
                    requestData.put("totalAmount", totalLoanRepaymentAmount);
                    requestData.put("currencyCode", loanRequest.getCurrency());
                    requestData.put("transactionAmount", "");
                    requestData.put("loanPeriod", loanRequest.getTenorValue() + " " + loanRequest.getTenorPeriod());
                    requestData.put("rateByPercentage", String.valueOf(loanRequest.getInterestRate()));

                    EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                    emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                    emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                    emailNotificationRequestDto.setSubject("Loan Application Rejected -- No Action Required");
                    emailNotificationRequestDto.setData(requestData.toMap());
                    emailNotificationRequestDto.setTemplateCode(loanRequestRejectedTemplate);

                    EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                    meta.setPersonalizations(recipientEmails);
                    emailNotificationRequestDto.setMeta(meta);

                    logNotificationDispatch(CLASS_NAME, loanRequest.getRequestId(), loanRequestRejectedTemplate,
                            emailNotificationRequestDto.getSubject(), recipientEmails, loanRequest.getEmails());
                    ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                    String errors = null;
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        if (response.getBody().has(MESSAGE))
                            errors = response.getBody().get(MESSAGE).asText();
                    }
                    logNotificationResponse(CLASS_NAME, loanRequest.getRequestId(), response, errors);

                    commonUtil.persistEmailNotifications(null, loanRequest.getRequestId(), loanRequest.getStatus(), recipientEmails, NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT, requestData, response, errors);
                } else {
                    log.info("{} | Skipping rejection notification because total repayment amount resolved to zero for requestId={}",
                            CLASS_NAME, loanRequest.getRequestId());
                }
            }
        } catch (
                Exception e) {
            log.error("EmailNotificationService | sendEmailNotificationOnLoanRejectionAction | An error occurred: {}", e.getLocalizedMessage(), e);
        }
    }

    @Async("asyncTaskExecutor")
    public void sendLoanDisbursementEmailNotification(LoanModel loan, Double disbursedAmount) {
        final String CLASS_NAME = "EmailNotificationService.sendLoanDisbursementEmailNotification";

        if (!Boolean.TRUE.equals(loan.getIsDisburseNotificationReq())) {
            log.info("EmailNotificationService | sendLoanDisbursementEmailNotification | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                    "Skipping the sending of email notification", loan.getCustomerName(), loan.getAcctNo(), loan.getLoanId());
            return;
        }
        log.info("EmailNotificationService | sendLoanDisbursementEmailNotification |  sending loan disbursement notification ....");
        try {
            if (loan.getEmails() == null) {
                log.info("EmailNotificationService | sendLoanDisbursementEmailNotification | customer does not have an email address assigned...");
            } else {
                LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan, true);
                BigDecimal totalRepaymentAmount = loan.getPrincipal().add(loanOutstandingBalanceDto.getTotalFullTermInterest());
                if (totalRepaymentAmount.compareTo(BigDecimal.ZERO) > 0 && loan.getEmails() != null) {

                    List<Personalization> recipientEmails = new LinkedList<>();

                    List<String> emails = new ArrayList<>();
                    try {
                        emails = objectMapper.readValue(loan.getEmails(), new TypeReference<List<String>>() {
                        });
                    } catch (JsonProcessingException e) {
                        log.error("EmailNotificationService | sendLoanDisbursementEmailNotification | An error occurred: {}", e.getLocalizedMessage(), e);
                    }

                    for (String email : emails) {
                        Personalization personalization = Personalization.builder()
                                .name(loan.getCustomerName())
                                .address(email)
                                .build();
                        recipientEmails.add(personalization);
                    }

                    if (recipientEmails.isEmpty()) {
                        log.info("EmailNotificationService | sendLoanDisbursementEmailNotification | Email address(es) not found for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                                "Skipping the sending of email notification", loan.getCustomerName(), loan.getAcctNo(), loan.getLoanId());
                    } else {
                        JSONObject requestData = new JSONObject();
                        requestData.put("customerAccountNumber", loan.getDisburseAcct());
                        requestData.put("customerAccountName", loan.getCustomerName());
                        requestData.put("productName", loan.getProductName());
                        requestData.put("currencyCode", loan.getCurrency());
                        requestData.put("loanAmount", disbursedAmount);
                        requestData.put("loanPeriod", loan.getTenorValue() + " " + loan.getTenorPeriod());
                        requestData.put("rateByPercentage", String.valueOf(loan.getInterestRate()));
                        requestData.put("totalAmount", totalRepaymentAmount);
                        EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                        emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                        emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                        emailNotificationRequestDto.setSubject("Loan Disbursement Notification -- No Action Required");
                        emailNotificationRequestDto.setData(requestData.toMap());
                        emailNotificationRequestDto.setTemplateCode(loanDisbursementCustomerTemplate);

                        EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                        meta.setPersonalizations(recipientEmails);
                        attachRepaymentScheduleIfPresent(meta, loan);
                        emailNotificationRequestDto.setMeta(meta);
                        logNotificationDispatch(CLASS_NAME, loan.getLoanId(), loanDisbursementCustomerTemplate,
                                emailNotificationRequestDto.getSubject(), recipientEmails, loan.getEmails());
                        ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                        String errors = null;
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            if (response.getBody().has(MESSAGE))
                                errors = response.getBody().get(MESSAGE).asText();
                        }
                        logNotificationResponse(CLASS_NAME, loan.getLoanId(), response, errors);

                        commonUtil.persistEmailNotifications(loan.getLoanId(), null, loan.getStatus(), recipientEmails, NotificationEventType.LOAN_DISBURSEMENT_EVENT, requestData, response, errors);
                    }
                } else {
                    log.info("{} | Skipping disbursement notification because total repayment amount is not greater than zero for loanId={}",
                            CLASS_NAME, loan.getLoanId());
                }
            }
        } catch (Exception e) {
            log.error("EmailNotificationService | sendLoanDisbursementEmailNotification | An error occurred: {}", e.getLocalizedMessage(), e);
        }
    }

    @Async("asyncTaskExecutor")
    public void sendNewLoanRequestsEmailNotification(LoanRequestModel loanRequest) {
        final String CLASS_NAME = "EmailNotificationService.sendNewLoanRequestsEmailNotification";
        log.info("EmailNotificationService | sendNewLoanRequestsEmailNotification |  sending notifications for new loan requests...");
        try {

            if (!Boolean.TRUE.equals(loanRequest.getIsDisburseNotificationReq())) {
                log.info("EmailNotificationService | sendNewLoanRequestsEmailNotification | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                        "Skipping the sending of email notification", loanRequest.getCustomerName(), loanRequest.getAcctNo(), loanRequest.getLoanId());
                return;
            }
            UserProfileDto[] users = commonUtil.fetchAllUsersByPermission(LOAN_APPROVE_REJECT_PERMISSION);
            log.info("{} | Retrieved users by permission for requestId={} | permission={} | userCount={}",
                    CLASS_NAME, loanRequest.getRequestId(), LOAN_APPROVE_REJECT_PERMISSION, users == null ? 0 : users.length);

            if (users != null) {
                List<Personalization> recipientEmails = new LinkedList<>();
                for (UserProfileDto user : users) {
                    Personalization personalization = Personalization.builder()
                            .name(commonUtil.getUserFullName(user))
                            .address(user.getEmail())
                            .build();
                    recipientEmails.add(personalization);
                }

                if (recipientEmails.isEmpty()) {
                    log.info("EmailNotificationService | sendNewLoanRequestsEmailNotification | Email address(es) not found for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                            "Skipping the sending of email notification", loanRequest.getCustomerName(), loanRequest.getAcctNo(), loanRequest.getRequestId());
                } else {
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

                    logNotificationDispatch(CLASS_NAME, loanRequest.getRequestId(), newLoanRequestTemplate,
                            emailNotificationRequestDto.getSubject(), recipientEmails, loanRequest.getEmails());
                    ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailNotificationRequestDto);
                    String errors = null;
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        if (response.getBody().has(MESSAGE))
                            errors = response.getBody().get(MESSAGE).asText();
                    }
                    logNotificationResponse(CLASS_NAME, loanRequest.getRequestId(), response, errors);

                    commonUtil.persistEmailNotifications(null, loanRequest.getRequestId(), loanRequest.getStatus(), recipientEmails, NotificationEventType.NEW_LOAN_REQUEST_EVENT, requestData, response, errors);
                }
            }
        } catch (Exception e) {
            log.error("EmailNotificationService | sendNewLoanRequestsEmailNotification | An error occurred: {}", e.getLocalizedMessage(), e);
        }
    }

    public ResponseBodyWrapperDto<Page<EmailNotificationResponseDto>> retrieveAllEmailNotifications(Pageable pageable) {
        log.info("EmailNotificationService | retrieveAllEmailNotifications | fetch all email notifications");
        Page<EmailNotificationResponseDto> emailNotificationResponse = emailNotificationsRepository.findAll(pageable)
                .map(emailNotification -> {
                    EmailNotificationResponseDto emailNotificationResponseDto = new EmailNotificationResponseDto();
                    BeanUtils.copyProperties(emailNotification, emailNotificationResponseDto);
                    return emailNotificationResponseDto;
                });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), emailNotificationResponse);
    }

    public ResponseBodyWrapperDto<Page<EmailNotificationResponseDto>> fetchEmailNotificationsByNotificationEventType(NotificationEventType notificationEventType, Pageable pageable) {
        log.info("EmailNotificationService | fetchEmailNotificationsByNotificationEventType | fetch email notifications pageNo: {} for notificationEventType [{}] ", pageable.getPageNumber(), notificationEventType);

        Page<EmailNotificationResponseDto> emailNotificationResponse = emailNotificationsRepository.findByNotificationEventTypeOrderByDateCreatedDesc(notificationEventType, pageable)
                .map(emailNotification -> {
                    EmailNotificationResponseDto emailNotificationResponseDto = new EmailNotificationResponseDto();
                    BeanUtils.copyProperties(emailNotification, emailNotificationResponseDto);
                    return emailNotificationResponseDto;
                });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), emailNotificationResponse);
    }

    private void logNotificationDispatch(String methodName, Object referenceId, String templateCode, String subject,
                                         List<Personalization> recipients, Object rawEmailsField) {
        log.info("{} | Preparing notification | referenceId={} | templateCode={} | subject={} | recipientCount={} | rawEmailsPresent={}",
                methodName,
                referenceId,
                templateCode,
                subject,
                recipients == null ? 0 : recipients.size(),
                rawEmailsField != null && StringUtils.isNotBlank(String.valueOf(rawEmailsField)));
    }

    private void logNotificationResponse(String methodName, Object referenceId, ResponseEntity<JsonNode> response, String errors) {
        if (response == null) {
            log.warn("{} | Notification sender returned null response | referenceId={} | errors={}", methodName, referenceId, errors);
            return;
        }

        if (!response.getStatusCode().is2xxSuccessful()) {
            log.warn("{} | Notification sender returned non-success status | referenceId={} | statusCode={} | errors={}",
                    methodName, referenceId, response.getStatusCode(), errors);
            return;
        }

        log.info("{} | Notification sender returned success | referenceId={} | statusCode={}",
                methodName, referenceId, response.getStatusCode());
    }

    private void attachRepaymentScheduleIfPresent(EmailNotificationRequestDto.Meta meta, UUID loanId) {
        if (meta == null || loanId == null) {
            return;
        }

        loanRepository.findByLoanId(loanId)
                .ifPresentOrElse(
                        loan -> attachRepaymentScheduleIfPresent(meta, loan),
                        () -> log.info("EmailNotificationService | attachRepaymentScheduleIfPresent | Loan not found for loanId={}. Sending notification without repayment schedule attachment.",
                                loanId)
                );
    }

    private void attachRepaymentScheduleIfPresent(EmailNotificationRequestDto.Meta meta, LoanModel loan) {
        if (meta == null || loan == null) {
            return;
        }

        List<EmailNotificationRequestDto.Attachment> attachments = safelyBuildLoanRepaymentScheduleAttachments(loan);
        if (attachments != null && !attachments.isEmpty()) {
            meta.setAttachments(attachments);
        }
    }

    private void attachRepaymentScheduleIfPresent(EmailNotificationRequestDto.Meta meta, LoanModel loan,
                                                  List<LoanRepaymentScheduleDto> repaymentSchedule) {
        if (meta == null || loan == null || repaymentSchedule == null || repaymentSchedule.isEmpty()) {
            return;
        }

        List<EmailNotificationRequestDto.Attachment> attachments =
                buildLoanRepaymentScheduleAttachments(loan, repaymentSchedule);
        if (attachments != null && !attachments.isEmpty()) {
            meta.setAttachments(attachments);
        }
    }

    private List<Personalization> buildRecipients(
            String customerName,
            String relationshipOfficerEmail,
            String relationshipOfficerName,
            Object emailsField,
            String internalEmail
    ) {
        List<Personalization> recipients = new LinkedList<>();
        if (StringUtils.isNotBlank(relationshipOfficerEmail)) {
            recipients.add(Personalization.builder()
                    .name(StringUtils.isNotBlank(relationshipOfficerName) ? relationshipOfficerName : relationshipOfficerEmail)
                    .address(relationshipOfficerEmail)
                    .build());
        }
        if (emailsField != null) {
            String emailsStr = String.valueOf(emailsField);

            if (containsValidEmail(emailsStr)) {
                if (emailsStr.contains("[")) {
                    try {
                        List<String> emails = objectMapper.readValue(emailsStr, new TypeReference<List<String>>() {
                        });
                        for (String email : emails) {
                            String sanitized = CommonUtil.sanitizeEmail(email);
                            if (sanitized != null) {
                                recipients.add(Personalization.builder()
                                        .name(customerName)
                                        .address(sanitized)
                                        .build());
                            }
                        }
                    } catch (Exception ignore) {
                        String sanitized = CommonUtil.sanitizeEmail(emailsStr);
                        if (sanitized != null) {
                            recipients.add(Personalization.builder()
                                    .name(customerName)
                                    .address(sanitized)
                                    .build());
                        }
                    }
                } else {
                    String sanitized = CommonUtil.sanitizeEmail(emailsStr);
                    if (sanitized != null) {
                        recipients.add(Personalization.builder()
                                .name(customerName)
                                .address(sanitized)
                                .build());
                    }
                }
            }
        }
        if (containsValidEmail(internalEmail)) {
            recipients.add(Personalization.builder()
                    .name("All")
                    .address(internalEmail)
                    .build());
        }

        return recipients;
    }

    @Async("asyncTaskExecutor")
    public void sendLoanLiquidationNotification(LoanLiquidationNotificationDto dto, LoanModel loan) {
        final String CLASS_NAME = "EmailNotificationService.sendLoanLiquidationNotification";
        if (loan == null) {
            log.info("{} | Loan is null for loanId={}. Skipping liquidation notification.", CLASS_NAME, dto.getLoanId());
            return;
        }

        LoanStatus loanStatus = loan.getStatus();

        if (!Boolean.TRUE.equals(loan.getIsDisburseNotificationReq())) {
            log.info("EmailNotificationService | sendLoanLiquidationNotification | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                    "Skipping the sending of email notification", loan.getCustomerName(), loan.getAcctNo(), loan.getLoanId());
            return;
        }

        if (customEmailNotification) {
            try {
                String customerEmails = dto.getCustomerEmails() != null ? dto.getCustomerEmails() : null;

                List<Personalization> recipients = buildRecipients(
                        dto.getCustomerName(),
                        dto.getRelationshipOfficerEmail(),
                        dto.getRelationshipOfficerName(),
                        dto.getCustomerEmails(),
                        internalNotificationEmailAddress
                );

                if (customerEmails == null) {
                    log.info("{} | No recipients found for loanId={}", CLASS_NAME, dto.getLoanId());
                    return;
                }

                JSONObject requestData = new JSONObject();
                requestData.put("customerName", dto.getCustomerName());
                requestData.put("accountNumber", dto.getFacilityAccountNumber());
                requestData.put("facilityType", dto.getFacilityType());

                if (dto.getLiquidationType().equals(LiquidationEvent.FULL_LIQUIDATION)) {
                    requestData.put("liquidationAmount",
                            CommonUtil.totalAmountFormat(dto.getLiquidationAmount()));
                    requestData.put("dateOfLiquidation", String.valueOf(dto.getLiquidationDate()));
                    requestData.put("outstandingBalance", "None");
                } else {
                    requestData.put("partLiquidationAmount",
                            CommonUtil.totalAmountFormat(dto.getLiquidationAmount()));
                    requestData.put("outstandingBalance",
                            CommonUtil.totalAmountFormat(dto.getOutstandingBalance()));
                    requestData.put("valueDate", String.valueOf(dto.getLiquidationDate()));
                }

                String template;
                String subject;
                NotificationEventType eventType;

                if (dto.getLiquidationType().equals(LiquidationEvent.FULL_LIQUIDATION)) {
                    template = fullLiquidationApprovedTemplate;
                    subject = fullLiquidationApprovedSubject;
                    eventType = NotificationEventType.FULL_LIQUIDATION_EVENT;
                } else {
                    template = partialLiquidationApprovedTemplate;
                    subject = partialLiquidationApprovedSubject;
                    eventType = NotificationEventType.PARTIAL_LIQUIDATION_EVENT;
                }

                EmailNotificationRequestDto emailDto = new EmailNotificationRequestDto();
                emailDto.setMedium(EMAIL_MEDIUM);
                emailDto.setService(Constants.SYSTEM_NAME);
                emailDto.setSubject(
                        subject.replace("[Facility/Account Number]",
                                dto.getFacilityAccountNumber())
                );
                emailDto.setTemplateCode(template);
                emailDto.setData(requestData.toMap());
                emailDto.setRecipient(customerEmails);

                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                meta.setPersonalizations(recipients);
                if (dto.getLiquidationType().equals(LiquidationEvent.PARTIAL_LIQUIDATION)) {
                    attachRepaymentScheduleIfPresent(meta, loan, dto.getRepaymentSchedule());
                }
                emailDto.setMeta(meta);

                try {
                    log.info("LOAN LIQUIDATION REQUEST PAYLOAD: {}", objectMapper.writeValueAsString(emailDto));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(e);
                }
                logNotificationDispatch(CLASS_NAME, dto.getLoanId(), template,
                        emailDto.getSubject(), recipients, dto.getCustomerEmails());
                ResponseEntity<JsonNode> response =
                        emailNotificationSender.sendEmailNotificationUsingSystemAccount(emailDto);

                try {
                    log.info("LOAN LIQUIDATION RESPONSE PAYLOAD: {}", objectMapper.writeValueAsString(response));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(e);
                }

                String errors = null;
                if (response != null && !response.getStatusCode().is2xxSuccessful()) {
                    if (response.getBody() != null && response.getBody().has(MESSAGE)) {
                        errors = response.getBody().get(MESSAGE).asText();
                    }
                }
                logNotificationResponse(CLASS_NAME, dto.getLoanId(), response, errors);

                commonUtil.persistEmailNotifications(
                        dto.getLoanId(),
                        null,
                        loanStatus,
                        recipients,
                        eventType,
                        requestData,
                        response,
                        errors
                );

            } catch (Exception e) {
                log.error("EmailNotificationService | sendLoanLiquidationNotification | Error: {}",
                        e.getMessage(), e);
            }
        } else {
            log.info("No default template foe liquidation");
        }
    }

    /**
     * Sends debit attestation email notification for a loan with schedules due on the business date.
     * Uses system account as this is typically invoked from a scheduled job.
     */
    public void sendDebitAttestationNotification(LoanModel loan, List<LoanRepaymentScheduleModel> schedules,
                                                 LocalDate businessDate) {


        if (!Boolean.TRUE.equals(loan.getIsDisburseNotificationReq())) {
            log.info("EmailNotificationService | sendDebitAttestationNotification | Email notification not enabled for [customer = {}] of [customerAccount ={}] and [loanId={}]  " +
                    "Skipping the sending of email notification", loan.getCustomerName(), loan.getAcctNo(), loan.getLoanId());
            return;
        }
        if (customEmailNotification) {
            final String CLASS_NAME = "EmailNotificationService.sendDebitAttestationNotification";

            if (schedules == null || schedules.isEmpty()) {
                log.debug("{} | No schedules to send attestation for loanId={}", CLASS_NAME, loan.getLoanId());
                return;
            }

            List<Personalization> recipients = buildRecipients(
                    loan.getCustomerName(),
                    loan.getRelationshipOfficerEmail(),
                    loan.getRelationshipOfficerName(),
                    loan.getEmails(),
                    internalNotificationEmailAddress
            );

            if (recipients.isEmpty()) {
                log.info("{} | No recipients found for loanId={}, skipping debit attestation email", CLASS_NAME, loan.getLoanId());
                return;
            }

            BigDecimal principalAmount = schedules.stream()
                    .map(s -> s.getPrincipal() != null ? s.getPrincipal() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal interestAmount = schedules.stream()
                    .map(s -> s.getInterest() != null ? s.getInterest() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal penaltyAmount = schedules.stream()
                    .map(s -> s.getPenalty() != null ? s.getPenalty() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalDebits = principalAmount.add(interestAmount).add(penaltyAmount);

            BigDecimal openingBalance = schedules.get(0).getOpeningPrincipalBalance() != null
                    ? schedules.get(0).getOpeningPrincipalBalance() : BigDecimal.ZERO;
            BigDecimal closingBalance = schedules.get(schedules.size() - 1).getOutstandingPrincipalBalance() != null
                    ? schedules.get(schedules.size() - 1).getOutstandingPrincipalBalance() : BigDecimal.ZERO;

            LocalDate periodStart = schedules.stream()
                    .map(LoanRepaymentScheduleModel::getScheduleStartDate)
                    .filter(Objects::nonNull)
                    .min(LocalDate::compareTo)
                    .orElse(businessDate.withDayOfMonth(1));
            LocalDate periodEnd = schedules.stream()
                    .map(LoanRepaymentScheduleModel::getDueDate)
                    .filter(Objects::nonNull)
                    .max(LocalDate::compareTo)
                    .orElse(businessDate);
            DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy");
            String statementPeriod = periodStart.format(dateFormatter) + " – " + periodEnd.format(dateFormatter);

            List<Map<String, Object>> transactions = schedules.stream()
                    .map(schedule -> {
                        Map<String, Object> transaction = new LinkedHashMap<>();

                        BigDecimal principal = schedule.getPrincipal() != null ? schedule.getPrincipal() : BigDecimal.ZERO;
                        BigDecimal interest = schedule.getInterest() != null ? schedule.getInterest() : BigDecimal.ZERO;
                        BigDecimal penalty = schedule.getPenalty() != null ? schedule.getPenalty() : BigDecimal.ZERO;
                        BigDecimal amount = principal.add(interest).add(penalty);

                        String description;
                        if (principal.compareTo(BigDecimal.ZERO) > 0 && interest.compareTo(BigDecimal.ZERO) > 0) {
                            description = "Loan Principal and Interest Payment";
                        } else if (principal.compareTo(BigDecimal.ZERO) > 0) {
                            description = "Loan Principal Payment";
                        } else if (interest.compareTo(BigDecimal.ZERO) > 0) {
                            description = "Loan Interest Payment";
                        } else if (penalty.compareTo(BigDecimal.ZERO) > 0) {
                            description = "Loan Penalty Payment";
                        } else {
                            description = "Loan Repayment";
                        }

                        LocalDate transactionDate = schedule.getDueDate() != null
                                ? schedule.getDueDate()
                                : businessDate;

                        transaction.put("date", transactionDate.format(dateFormatter));
                        transaction.put("description", description);
                        transaction.put("amount", CommonUtil.totalAmountFormat(amount));

                        return transaction;
                    })
                    .collect(Collectors.toList());

            JSONObject requestData = new JSONObject();
            requestData.put("customerName", loan.getCustomerName() != null ? loan.getCustomerName() : "");
            requestData.put("accountNumber", loan.getLoanAccount() != null ? loan.getLoanAccount() : loan.getAcctNo());
            requestData.put("statementPeriod", statementPeriod);
            requestData.put("currencyCode", loan.getCurrency() != null ? loan.getCurrency() : "");
            requestData.put("openingBalance", CommonUtil.totalAmountFormat(openingBalance));
            requestData.put("principalAmount", CommonUtil.totalAmountFormat(principalAmount));
            requestData.put("interestAmount", CommonUtil.totalAmountFormat(interestAmount));
            requestData.put("penaltyAmount", CommonUtil.totalAmountFormat(penaltyAmount));
            requestData.put("totalDebits", CommonUtil.totalAmountFormat(totalDebits));
            requestData.put("closingBalance", CommonUtil.totalAmountFormat(closingBalance));
            requestData.put("businessName", loan.getCustomerName() != null ? loan.getCustomerName() : "");
            requestData.put("dueDate", businessDate.format(dateFormatter));
            requestData.put("transactions", transactions);

            EmailNotificationRequestDto emailDto = new EmailNotificationRequestDto();
            emailDto.setMedium(EMAIL_MEDIUM);
            emailDto.setService(Constants.SYSTEM_NAME);
            emailDto.setSubject(debitAttestationSubject.replace("[Loan Account]", requestData.optString("loanAccountNumber", "")));
            emailDto.setTemplateCode(debitAttestationTemplate);
            emailDto.setData(requestData.toMap());
            emailDto.setRecipient(recipients.stream().map(Personalization::getAddress).reduce((a, b) -> a + "," + b).orElse(""));

            EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
            meta.setPersonalizations(recipients);
            attachRepaymentScheduleIfPresent(meta, loan);
            emailDto.setMeta(meta);

            try {
                log.info("ATTESTATION OF DEBIT EMAIL REQUEST PAYLOAD: {}", objectMapper.writeValueAsString(emailDto));
                logNotificationDispatch(CLASS_NAME, loan.getLoanId(), debitAttestationTemplate,
                        emailDto.getSubject(), recipients, loan.getEmails());
                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotificationUsingSystemAccount(emailDto);
                log.info("ATTESTATION OF DEBIT EMAIL RESPONSE PAYLOAD: {}", objectMapper.writeValueAsString(response));

                String errors = null;
                if (response != null && !response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().has(MESSAGE)) {
                    errors = response.getBody().get(MESSAGE).asText();
                }
                logNotificationResponse(CLASS_NAME, loan.getLoanId(), response, errors);
                commonUtil.persistEmailNotifications(loan.getLoanId(), null, loan.getStatus(), recipients,
                        NotificationEventType.DEBIT_ATTESTATION_EVENT, requestData, response, errors);
                log.info("{} | Debit attestation email sent for loanId={}", CLASS_NAME, loan.getLoanId());
            } catch (Exception e) {
                log.error("{} | Error sending debit attestation email for loanId={}: {}", CLASS_NAME, loan.getLoanId(), e.getMessage(), e);
            }
        } else {
            log.info("No default custom attestation");
        }
    }


    @Async("asyncTaskExecutor")
    public void sendAnnualFeeChargeNotification(LoanRequestModel loanRequest,
                                                Collection<ChargeAndTaxModel> chargeAndTaxModels,
                                                LocalDate effectiveDate) {

        final String className = "EmailNotificationService.sendAnnualFeeChargeNotification";
        if (!Boolean.TRUE.equals(loanRequest.getIsDisburseNotificationReq())) {
            log.info("{} | Email notification not enabled for requestId={}", className, loanRequest.getRequestId());
            return;
        }
        if (customEmailNotification) {


            try {
                List<ChargeAndTaxModel> feeCharges = chargeAndTaxModels == null ? Collections.emptyList()
                        : chargeAndTaxModels.stream()
                        .filter(Objects::nonNull)
                        .filter(charge -> charge.getCharge() != null && charge.getCharge().compareTo(BigDecimal.ZERO) > 0)
                        .filter(charge -> !StringUtils.containsIgnoreCase(defaultString(charge.getDescription()), "tax"))
                        .toList();

                if (feeCharges.isEmpty()) {
                    log.info("{} | No fee charges found for requestId={}", className, loanRequest.getRequestId());
                    return;
                }

                List<Personalization> recipients = buildRecipients(
                        loanRequest.getCustomerName(),
                        null,
                        null,
                        loanRequest.getEmails(),
                        null
                );

                if (recipients.isEmpty()) {
                    log.info("{} | No recipients found for requestId={}", className, loanRequest.getRequestId());
                    return;
                }

                BigDecimal totalFeeAmount = feeCharges.stream()
                        .map(ChargeAndTaxModel::getCharge)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                JSONObject requestData = new JSONObject();
                requestData.put("customerName", loanRequest.getCustomerName());
                requestData.put("chargedAmount", CommonUtil.totalAmountFormat(totalFeeAmount));
                requestData.put("facilityType", loanRequest.getProductName());
                requestData.put("accountNumber", loanRequest.getLoanAccount());
                requestData.put("initialFee", CommonUtil.totalAmountFormat(totalFeeAmount));
                requestData.put("annualFee", CommonUtil.totalAmountFormat(totalFeeAmount));
                requestData.put("effectiveDate", effectiveDate != null
                        ? effectiveDate.format(DateTimeFormatter.ofPattern("dd MMMM yyyy"))
                        : LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMMM yyyy")));
                requestData.put("contactDetails", internalNotificationEmailAddress);

                EmailNotificationRequestDto emailDto = new EmailNotificationRequestDto();
                emailDto.setMedium(EMAIL_MEDIUM);
                emailDto.setService(Constants.SYSTEM_NAME);
                emailDto.setSubject(confirmationOfFeeChargeSubject.replace("[Facility/Account Number]", loanRequest.getLoanAccount()));
                emailDto.setTemplateCode(confirmationOfFeeChargeTemplate);
                emailDto.setData(requestData.toMap());
                emailDto.setRecipient(recipients.stream().map(Personalization::getAddress).reduce((a, b) -> a + "," + b).orElse(""));

                EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                meta.setPersonalizations(recipients);
                attachRepaymentScheduleIfPresent(meta, loanRequest.getLoanId());
                emailDto.setMeta(meta);

                try {
                    log.info("CONFIRMATION OF FEE CHARGE EMAIL REQUEST PAYLOAD: {}", objectMapper.writeValueAsString(emailDto));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(e);
                }

                logNotificationDispatch(className, loanRequest.getRequestId(), confirmationOfFeeChargeTemplate,
                        emailDto.getSubject(), recipients, loanRequest.getEmails());
                ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotification(emailDto);

                try {
                    log.info("CONFIRMATION OF FEE CHARGE EMAIL RESPONSE PAYLOAD: {}", objectMapper.writeValueAsString(response));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException(e);
                }

                String errors = null;
                if (response != null && !response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().has(MESSAGE)) {
                    errors = response.getBody().get(MESSAGE).asText();
                } else if (response == null) {
                    errors = "Notification service returned no response";
                }
                logNotificationResponse(className, loanRequest.getRequestId(), response, errors);

                commonUtil.persistEmailNotifications(
                        loanRequest.getLoanId(),
                        loanRequest.getRequestId(),
                        loanRequest.getStatus(),
                        recipients,
                        NotificationEventType.ANNUAL_FEE_CHARGE_EVENT,
                        requestData,
                        response,
                        errors
                );
            } catch (Exception e) {
                log.error("{} | Error sending annual fee charge notification for requestId={}: {}", className, loanRequest.getRequestId(), e.getMessage(), e);
            }
        } else {
            log.info("No default fee notice template");
        }
    }


    private List<EmailNotificationRequestDto.Attachment> safelyBuildLoanRepaymentScheduleAttachments(LoanModel loan) {
        try {
            return buildLoanRepaymentScheduleAttachments(loan);
        } catch (Exception exception) {
            log.error("EmailNotificationService | safelyBuildLoanRepaymentScheduleAttachments | Attachment generation failed for loanId={}. Sending notification without attachment. Reason: {}",
                    loan.getLoanId(), exception.getLocalizedMessage(), exception);
            return Collections.emptyList();
        }
    }

    private List<EmailNotificationRequestDto.Attachment> buildLoanRepaymentScheduleAttachments(LoanModel loan) {
        try {
            List<LoanRepaymentScheduleDto> repaymentSchedule = resolveRepaymentScheduleForAttachment(loan);
            return buildLoanRepaymentScheduleAttachments(loan, repaymentSchedule);
        } catch (Exception exception) {
            log.error("EmailNotificationService | buildLoanRepaymentScheduleAttachments | Unable to build repayment schedule attachment for loanId={} due to: {}",
                    loan.getLoanId(), exception.getLocalizedMessage(), exception);
            return Collections.emptyList();
        }
    }

    private List<EmailNotificationRequestDto.Attachment> buildLoanRepaymentScheduleAttachments(
            LoanModel loan,
            List<LoanRepaymentScheduleDto> repaymentSchedule) {
        try {
            if (repaymentSchedule == null || repaymentSchedule.isEmpty()) {
                log.info("EmailNotificationService | buildLoanRepaymentScheduleAttachments | No repayment schedule found for loanId={}", loan.getLoanId());
                return Collections.emptyList();
            }

            byte[] pdfBytes = generateLoanRepaymentSchedulePdf(loan, repaymentSchedule);
            DocumentUploadResponse uploadResponse = uploadRepaymentSchedulePdf(loan, pdfBytes);
            if (uploadResponse == null || uploadResponse.getData() == null || StringUtils.isBlank(uploadResponse.getData().getUrl())) {
                log.info("EmailNotificationService | buildLoanRepaymentScheduleAttachments | Upload response missing URL for loanId={}", loan.getLoanId());
                return Collections.emptyList();
            }

            EmailNotificationRequestDto.Attachment attachment = new EmailNotificationRequestDto.Attachment();
            attachment.setUrl(uploadResponse.getData().getUrl());
            attachment.setFileName("Loan Repayment Schedule");
            attachment.setFileType("pdf");
            return List.of(attachment);
        } catch (Exception exception) {
            log.error("EmailNotificationService | buildLoanRepaymentScheduleAttachments | Unable to build repayment schedule attachment for loanId={} due to: {}",
                    loan.getLoanId(), exception.getLocalizedMessage(), exception);
            return Collections.emptyList();
        }
    }

    private List<LoanRepaymentScheduleDto> resolveRepaymentScheduleForAttachment(LoanModel loan) {
        List<LoanRepaymentScheduleDto> persistedSchedule = loanRepaymentScheduleRepository
                .findByLoanIdOrderByDueDateAsc(loan.getLoanId())
                .stream()
                .map(this::toLoanRepaymentScheduleDto)
                .toList();

        if (persistedSchedule.size() > 1) {
            return persistedSchedule;
        }

        try {
            LoanModel schedulePreviewLoan = new LoanModel();
            BeanUtils.copyProperties(loan, schedulePreviewLoan);
            // Use preview generation path (no DB write) for richer attachment schedule.
            schedulePreviewLoan.setLoanRequestType(null);

            List<LoanRepaymentScheduleDto> projectedSchedule = repaymentScheduleService.generateLoanRepaymentSchedule(
                    schedulePreviewLoan,
                    true,
                    false,
                    false,
                    false,
                    zeroIfNull(loan.getPrincipal())
            );

            if (projectedSchedule != null && !projectedSchedule.isEmpty()) {
                return projectedSchedule;
            }
        } catch (Exception exception) {
            log.warn("EmailNotificationService | resolveRepaymentScheduleForAttachment | Unable to compute projected schedule for loanId={}. Falling back to persisted schedule. Reason: {}",
                    loan.getLoanId(), exception.getLocalizedMessage());
        }

        return persistedSchedule;
    }

    private LoanRepaymentScheduleDto toLoanRepaymentScheduleDto(LoanRepaymentScheduleModel model) {
        LoanRepaymentScheduleDto dto = new LoanRepaymentScheduleDto();
        dto.setId(model.getId());
        dto.setLoanId(model.getLoanId());
        dto.setDueDate(model.getDueDate());
        dto.setPrincipal(model.getPrincipal());
        dto.setInterest(model.getInterest());
        dto.setTotalAmount(model.getTotalAmount());
        dto.setOutstandingPrincialBalance(model.getOutstandingPrincipalBalance());
        dto.setOpeningPrincialBalance(model.getOpeningPrincipalBalance());
        dto.setCurrency(model.getCurrency());
        dto.setPaymentStatus(model.getPaymentStatus());
        dto.setLoanStatus(model.getLoanStatus());
        dto.setScheduleStartDate(model.getScheduleStartDate());
        return dto;
    }

    private DocumentUploadResponse uploadRepaymentSchedulePdf(LoanModel loan, byte[] pdfBytes) {
        String filename = buildRepaymentScheduleFilename(loan);
        MultipartFile file = new InMemoryMultipartFile("file", filename, "application/pdf", pdfBytes);
        DocumentUploadResponse response = documentUploadClient.uploadDocument(
                file,
                "AWS_S3",
                "Others",
                "LOAN_MANAGEMENT",
                ""
        );

        if (response != null && response.isSuccess()) {
            return response;
        }

        String errorMessage = response != null ? response.getMessage() : "Unknown error";
        throw new IllegalStateException("Failed to upload repayment schedule PDF: " + errorMessage);
    }

    private byte[] generateLoanRepaymentSchedulePdf(LoanModel loan, List<LoanRepaymentScheduleDto> repaymentSchedule)
            throws DocumentException, IOException {
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4.rotate(), 24, 24, 24, 24);
            PdfWriter.getInstance(document, outputStream);
            document.open();

            Font titleFont = new Font(Font.HELVETICA, 14, Font.BOLD);
            Font bodyFont = new Font(Font.HELVETICA, 9, Font.NORMAL);
            Font headerFont = new Font(Font.HELVETICA, 9, Font.BOLD);

            addLetterheadImageIfPresent(document, "static/assets/email/sterling-letterhead-header.png", Image.ALIGN_RIGHT, 220f, 55f);
            document.add(new Paragraph(" "));

            Paragraph title = new Paragraph("Loan Repayment Schedule", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);
            document.add(new Paragraph(" "));
            document.add(new Paragraph(String.format("Customer Name: %s", defaultString(loan.getCustomerName())), bodyFont));
            document.add(new Paragraph(String.format("Loan Account: %s", defaultString(loan.getLoanAccount())), bodyFont));
            document.add(new Paragraph(String.format("Product Name: %s", defaultString(loan.getProductName())), bodyFont));
            document.add(new Paragraph(String.format("Currency: %s", defaultString(loan.getCurrency())), bodyFont));
            document.add(new Paragraph(String.format("Generated On: %s", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm"))), bodyFont));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{1.0f, 2.0f, 2.0f, 2.0f, 2.2f, 2.2f});
            table.setWidthPercentage(100);
            addTableHeader(table, headerFont, "No.", "Due Date", "Principal Repayment", "Interest Repayment", "Total Amount", "Outstanding Balance");

            for (int index = 0; index < repaymentSchedule.size(); index++) {
                LoanRepaymentScheduleDto schedule = repaymentSchedule.get(index);
                addTableCell(table, bodyFont, String.valueOf(index + 1), Element.ALIGN_CENTER);
                addTableCell(table, bodyFont, schedule.getDueDate() != null ? schedule.getDueDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy")) : "", Element.ALIGN_CENTER);
                addTableCell(table, bodyFont, CommonUtil.totalAmountFormat(zeroIfNull(schedule.getPrincipal())), Element.ALIGN_RIGHT);
                addTableCell(table, bodyFont, CommonUtil.totalAmountFormat(zeroIfNull(schedule.getInterest())), Element.ALIGN_RIGHT);
                addTableCell(table, bodyFont, CommonUtil.totalAmountFormat(zeroIfNull(schedule.getTotalAmount())), Element.ALIGN_RIGHT);
                addTableCell(table, bodyFont, CommonUtil.totalAmountFormat(zeroIfNull(schedule.getOutstandingPrincialBalance())), Element.ALIGN_RIGHT);
            }

            document.add(table);
            document.add(new Paragraph(" "));
            addLetterheadImageIfPresent(document, "static/assets/email/sterling-letterhead-footer.png", Image.ALIGN_CENTER, PageSize.A4.rotate().getWidth() - 48, 90f);
            document.close();
            return outputStream.toByteArray();
        }
    }

    private void addLetterheadImageIfPresent(Document document, String classpathAssetPath, int alignment, float maxWidth, float maxHeight) {
        try {
            ClassPathResource resource = new ClassPathResource(classpathAssetPath);
            if (!resource.exists()) {
                return;
            }

            byte[] imageBytes;
            try (var inputStream = resource.getInputStream()) {
                imageBytes = inputStream.readAllBytes();
            }

            Image image = Image.getInstance(imageBytes);
            image.setAlignment(alignment);
            image.scaleToFit(maxWidth, maxHeight);
            document.add(image);
        } catch (Exception exception) {
            log.warn("EmailNotificationService | addLetterheadImageIfPresent | Unable to load letterhead image {} due to: {}",
                    classpathAssetPath, exception.getLocalizedMessage());
        }
    }

    private void addTableHeader(PdfPTable table, Font font, String... headers) {
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, font));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cell.setPadding(6);
            table.addCell(cell);
        }
    }

    private void addTableCell(PdfPTable table, Font font, String value) {
        addTableCell(table, font, value, Element.ALIGN_LEFT);
    }

    private void addTableCell(PdfPTable table, Font font, String value, int horizontalAlignment) {
        PdfPCell cell = new PdfPCell(new Phrase(defaultString(value), font));
        cell.setPadding(5);
        cell.setHorizontalAlignment(horizontalAlignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        table.addCell(cell);
    }

    private BigDecimal zeroIfNull(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private String buildRepaymentScheduleFilename(LoanModel loan) {
        String reference = StringUtils.isNotBlank(loan.getLoanAccount()) ? loan.getLoanAccount() : String.valueOf(loan.getLoanId());
        String safeReference = reference.replaceAll("[^a-zA-Z0-9._-]", "_");
        return String.format("loan_repayment_schedule_%s_%s.pdf", safeReference, LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE));
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
}
