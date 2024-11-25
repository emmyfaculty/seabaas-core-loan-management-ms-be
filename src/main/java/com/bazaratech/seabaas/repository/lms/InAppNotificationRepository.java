package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.model.lms.InAppNotification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InAppNotificationRepository extends JpaRepository<InAppNotification, UUID> {

    List<InAppNotification> findAllByNotificationEventType(NotificationEventType notificationEventType);
    List<InAppNotification> findAllByNotificationEventTypeIn(List<NotificationEventType> notificationEventTypes);
}
