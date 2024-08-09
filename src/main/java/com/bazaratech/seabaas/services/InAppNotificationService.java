package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.user.RetrieveAllUsersByPermissionService;
import com.bazaratech.seabaas.client.user.RetrieveAllUsersByUserIdsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.InAppNotificationStatus;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.model.InAppNotification;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.InAppNotificationRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.services.EmailNotificationService.LOAN_APPROVE_REJECT_PERMISSION;

@Service
@Slf4j
public class InAppNotificationService {

    private final InAppNotificationRepository inAppNotificationRepository;
    private final RetrieveAllUsersByPermissionService retrieveAllUsersByPermissionService;
    private final LoanRepository loanRepository;
    private final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService;
    @Value("${notifications.in-app.new-loans-req-msg-template}")
    private String newLoansReqNotificationMsgTemplate;
    @Value("${notifications.in-app.loans-pending-approval-msg-template}")
    private String loansPendingApprovalMsgTemplate;
    private final ExecutorService executorService = new DelegatingSecurityContextExecutorService(Executors.newCachedThreadPool());

    @Autowired
    public InAppNotificationService(final InAppNotificationRepository inAppNotificationRepository,
                                    final RetrieveAllUsersByPermissionService retrieveAllUsersByPermissionService,
                                    final LoanRepository loanRepository, final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService) {
        this.inAppNotificationRepository = inAppNotificationRepository;
        this.retrieveAllUsersByPermissionService = retrieveAllUsersByPermissionService;
        this.loanRepository = loanRepository;
        this.retrieveAllUsersByUserIdsService = retrieveAllUsersByUserIdsService;
    }

    @Async("asyncTaskExecutor")
    public void generateInAppNotificationEvent(NotificationEventType notificationEventType, Boolean isLoan, UUID loanId) {
        try {
            CompletableFuture.runAsync(() -> {
                        SecurityContext context = SecurityContextHolder.getContext();
                        SecurityContextHolder.setContext(context);
                        String accessToken = context.getAuthentication().getCredentials().toString();

                        UserProfileDto userProfileDto = (UserProfileDto) context.getAuthentication().getPrincipal();

                        log.info("generateInAppNotificationEvent | Token: {}",accessToken);

                        InAppNotification notification = null;
                        List<String> recipientEmails = new ArrayList<>();
                        List<String> recipientRoles = new ArrayList<>();
                        if (notificationEventType.equals(NotificationEventType.NEW_LOAN_REQUEST_EVENT) ||
                                notificationEventType.equals(NotificationEventType.LOAN_APPROVAL_EVENT)) {
                            if (!inAppNotificationRepository.findByNotificationEventType(notificationEventType).isPresent()) {
                                switch (notificationEventType) {
                                    case NEW_LOAN_REQUEST_EVENT -> {
                                        UserProfileDto[] users = retrieveAllUsersByPermissionService.
                                                fetchAllUsersByPermission(LOAN_APPROVE_REJECT_PERMISSION, accessToken);
                                        if (users != null) {
                                            for (UserProfileDto user : users) {
                                                recipientEmails.add(user.getEmail());
                                                recipientRoles.addAll(user.getRoles());
                                            }
                                        }
                                        break;
                                    }
                                    case LOAN_APPROVAL_EVENT -> {
                                        if (isLoan) {
                                            Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
                                            StringBuilder userIds = null;
                                            if (loanOptional.isPresent()) {
                                                LoanModel loan = loanOptional.get();
                                                if (loan.getCreatedById() != null && loan.getReviewedById() != null) {
                                                    userIds = new StringBuilder().append(loan.getCreatedById())
                                                            .append(",").append(loan.getReviewedById());
                                                }
                                            }
                                            if (userIds != null) {
                                                UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(userIds.toString(), accessToken);
                                                for (UserProfileDto user : users) {
                                                    recipientEmails.add(user.getEmail());
                                                    recipientRoles.addAll(user.getRoles());
                                                }
                                            }
                                        }
                                        break;
                                    }
                                    default -> {
                                        log.info(notificationEventType.name() + "not supported");
                                        break;
                                    }
                                }

                                notification = InAppNotification.builder()
                                        .eventCount(1)
                                        .message(notificationEventType == NotificationEventType.NEW_LOAN_REQUEST_EVENT ? newLoansReqNotificationMsgTemplate : loansPendingApprovalMsgTemplate)
                                        .roles(recipientRoles)
                                        .recipientEmails(recipientEmails)
                                        .notificationEventType(notificationEventType)
                                        .createdBy(userProfileDto.getUsername())
                                        .createdById(userProfileDto.getId())
                                        .dateCreated(LocalDateTime.now())
                                        .status(InAppNotificationStatus.UNREAD)
                                        .build();

                                inAppNotificationRepository.save(notification);

                            } else {
                                notification = inAppNotificationRepository.findByNotificationEventType(notificationEventType).get();
                                notification.setEventCount(notification.getEventCount() + 1);
                                notification.setModifiedById(userProfileDto.getId());
                                notification.setModifiedBy(userProfileDto.getUsername());
                                notification.setDateModified(LocalDateTime.now());
                                notification.setStatus(InAppNotificationStatus.UNREAD);

                                List<String> updatedRecipients = notification.getRecipientEmails();
                                updatedRecipients.addAll(recipientEmails);
                                notification.setRecipientEmails(updatedRecipients);

                                List<String> updatedRoles = notification.getRoles();
                                updatedRoles.addAll(recipientRoles);
                                notification.setRoles(updatedRoles);
                                inAppNotificationRepository.save(notification);
                            }
                        }
                    },executorService);
        } catch (Exception ex) {
            log.warn("Error posting in-app notification: {}", ex.getMessage());
        }
    }

    public void reduceNotificationEventCount(NotificationEventType notificationEventType, UserProfileDto userProfileDto) {
        List<InAppNotification> existingNotifications = null;
        if (notificationEventType.equals(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT)) {
            existingNotifications =
                    inAppNotificationRepository.findAllByNotificationEventTypeIn(Arrays.asList(NotificationEventType.NEW_LOAN_REQUEST_EVENT));
        } else if (notificationEventType.equals(NotificationEventType.LOAN_APPROVAL_EVENT) ||
                notificationEventType.equals(NotificationEventType.LOAN_DISBURSEMENT_EVENT)) {
            existingNotifications =
                    inAppNotificationRepository.findAllByNotificationEventTypeIn(Arrays.asList(NotificationEventType.NEW_LOAN_REQUEST_EVENT,
                            NotificationEventType.LOAN_APPROVAL_EVENT));
        }

        if (existingNotifications.size() > 0) {
            existingNotifications.stream()
                    .forEach(inAppNotification -> {
                        if (inAppNotification.getEventCount() > 0) {
                            inAppNotification.setEventCount(inAppNotification.getEventCount() - 1);
                            inAppNotification.setModifiedBy(userProfileDto.getUsername());
                            inAppNotification.setModifiedById(userProfileDto.getId());
                            inAppNotification.setDateModified(LocalDateTime.now());
                            inAppNotificationRepository.save(inAppNotification);
                        }
                    });
        }
    }

    public ResponseBodyWrapperDto<List<String>> fetchNotification(UserProfileDto userProfileDto) {

        List<String> notificationMessages = inAppNotificationRepository.findAll()
                .stream()
                .filter(notification -> notification.getRoles().contains(userProfileDto.getRoles())
                        || notification.getRecipientEmails().contains(userProfileDto.getEmail()))
                .map(notification -> String.format(notification.getMessage(), notification.getEventCount()))
                .collect(Collectors.toList());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), notificationMessages);
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
}
