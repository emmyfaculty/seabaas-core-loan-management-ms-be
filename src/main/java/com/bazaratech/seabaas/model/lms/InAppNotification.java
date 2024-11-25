package com.bazaratech.seabaas.model.lms;

import com.bazaratech.seabaas.enums.InAppNotificationStatus;
import com.bazaratech.seabaas.enums.NotificationEventType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Table(name = "lm_in_app_notification")
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InAppNotification {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_recipient_emails")
    private List<String> recipientEmails;

    @NotNull
    @Column(name = "lm_event_count")
    private Integer eventCount;

    @NotNull
    @Column(name = "lm_message")
    private String message;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_notification_event_type")
    private NotificationEventType notificationEventType;

    @Column(name = "lm_roles")
    private List<String> roles;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_notification_status")
    private InAppNotificationStatus status;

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

    @Lob
    @Column(name = "lm_modified_by_id")
    private UUID modifiedById;
    @Basic(optional = false)
    @Column(name = "lm_modified_by")
    private String modifiedBy;
    @Basic(optional = false)
    @Column(name = "lm_date_modified")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateModified;
}