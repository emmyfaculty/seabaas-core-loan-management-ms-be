package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.EmailNotificationStatus;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.NotificationEventType;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Table(name = "lm_email_notification")
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailNotification {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @NotNull
    @Column(name = "lm_recipient_email")
    private String recipientEmail;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_notification_status")
    private EmailNotificationStatus status;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_notification_event_type")
    private NotificationEventType notificationEventType;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_current_loan_status")
    private LoanStatus loanStatus;

    @NotNull
    @Column(name = "lm_json_request_data", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String data;

    @Lob
    @Column(name = "lm_created_by_id")
    private UUID createdById;
    @Basic(optional = false)
    @Column(name = "lm_created_by")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;

    @Column(name = "lm_last_sent_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastSentDate;

    @Column(name = "lm_next_sent_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime nextSentDate;

    @Column(name = "lm_retry_count")
    private Integer retryCount;

    @Column(name = "lm_errors")
    private String errors;

    @Column(name = "lm_request_id")
    private UUID requestId;

    @Column(name = "lm_loan_id")
    private UUID loanId;
}
