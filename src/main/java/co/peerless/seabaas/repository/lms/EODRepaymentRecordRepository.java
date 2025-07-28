package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.EODRepaymentRecordModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface EODRepaymentRecordRepository extends JpaRepository<EODRepaymentRecordModel, UUID> {
    
    //Optional<EODRepaymentRecordModel> findByLoanIdAndRunDatAndStatus(UUID loanId, LocalDate localDate, String status);
}
