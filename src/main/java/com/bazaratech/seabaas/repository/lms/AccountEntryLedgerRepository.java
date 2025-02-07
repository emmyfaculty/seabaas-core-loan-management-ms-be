package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.DocumentStatus;
import com.bazaratech.seabaas.model.lms.AccountingEntryLedgerModel;
import com.bazaratech.seabaas.model.lms.AccountingEntryModel;
import com.bazaratech.seabaas.model.lms.SupportingDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;


@Repository
public interface AccountEntryLedgerRepository extends JpaRepository<AccountingEntryLedgerModel, UUID> {

    List<AccountingEntryLedgerModel> findAllByAccountingEntryId(UUID requestId);


}