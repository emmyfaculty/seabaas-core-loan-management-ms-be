package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.EquityContributionModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface EquityContributionRepository extends JpaRepository<EquityContributionModel, UUID> {

    Optional<EquityContributionModel> findEquityByRequestId(UUID requestId);
}
