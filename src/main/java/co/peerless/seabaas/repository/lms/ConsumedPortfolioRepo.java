package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.ConsumedPortfolioModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ConsumedPortfolioRepo extends JpaRepository<ConsumedPortfolioModel, UUID> {
    Optional<ConsumedPortfolioModel> findByProductIdAndStatus(UUID productId, String active);
}
