package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.AccountingEntryModel;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AccountingEntryRepository extends JpaRepository<AccountingEntryModel, UUID> {
}
