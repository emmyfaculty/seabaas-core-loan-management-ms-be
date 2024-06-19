package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.model.InAppNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InAppNotificationRepository extends JpaRepository<InAppNotification, UUID> {

    Optional<InAppNotification> findByNotificationEventType(NotificationEventType notificationEventType);
    List<InAppNotification> findAllByNotificationEventTypeIn(List<NotificationEventType> notificationEventTypes);
}
