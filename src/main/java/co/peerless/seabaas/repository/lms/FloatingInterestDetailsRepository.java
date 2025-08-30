package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.model.lms.FloatingInterestDetailsModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface FloatingInterestDetailsRepository extends JpaRepository<FloatingInterestDetailsModel, UUID> {

    Optional<FloatingInterestDetailsModel> findByInterestType(InterestRateTypeEnum interestType);
}
