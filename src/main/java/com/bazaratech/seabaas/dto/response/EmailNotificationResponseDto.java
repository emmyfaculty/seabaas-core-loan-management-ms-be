package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.EmailNotificationStatus;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class EmailNotificationResponseDto {

    private UUID id;
    private String recipientEmail;
    private EmailNotificationStatus status;
    private NotificationEventType notificationEventType;
    private LoanStatus loanStatus;
    private String data;
    private UUID createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private LocalDateTime lastSentDate;
    private LocalDateTime nextSentDate;
    private Integer retryCount;
    private String errors;
    private UUID requestId;
    private UUID loanId;
}
