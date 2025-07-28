package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.AccountingEntryModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;


@Repository
public interface AccountEntryRepository extends JpaRepository<AccountingEntryModel, UUID> {

    Optional<AccountingEntryModel> findByProductIdAndAccountEvent(@Param("productId") UUID productId, @Param("accountEvent") int accountEvent);
}