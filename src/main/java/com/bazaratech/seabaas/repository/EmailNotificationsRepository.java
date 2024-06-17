package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.EmailNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface EmailNotificationsRepository extends JpaRepository<EmailNotification, UUID> {
}
