package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.AccountingEntryLedgerModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;


@Repository
public interface AccountEntryLedgerRepository extends JpaRepository<AccountingEntryLedgerModel, UUID> {

    List<AccountingEntryLedgerModel> findAllByAccountingEntryId(UUID requestId);


}