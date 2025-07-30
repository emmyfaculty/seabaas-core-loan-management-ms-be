package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.CustomerObligorLimitModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerObligorLimitRepository extends JpaRepository<CustomerObligorLimitModel, UUID> {

    Optional<CustomerObligorLimitModel> findByCustomerId(String customerId);

}
