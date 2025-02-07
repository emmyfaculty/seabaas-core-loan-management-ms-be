package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.model.lms.AccountingEntryModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;


@Repository
public interface AccountEntryRepository extends JpaRepository<AccountingEntryModel, UUID> {

    Optional<AccountingEntryModel> findByProductIdAndAccountEvent(@Param("productId") UUID productId, @Param("accountEvent") int accountEvent);
}