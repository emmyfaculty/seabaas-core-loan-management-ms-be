package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.model.lms.EmailNotification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface EmailNotificationsRepository extends JpaRepository<EmailNotification, UUID> {
    public Page<EmailNotification> findByNotificationEventTypeOrderByDateCreatedDesc(NotificationEventType notificationEventType, Pageable page);
}
