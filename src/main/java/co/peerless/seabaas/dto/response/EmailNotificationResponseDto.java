package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.enums.EmailNotificationStatus;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.NotificationEventType;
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
