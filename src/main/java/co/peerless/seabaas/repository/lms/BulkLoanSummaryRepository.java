package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.LoanBookingType;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BulkLoanSummaryRepository extends JpaRepository<BulkLoanSummaryModel, UUID>, JpaSpecificationExecutor<BulkLoanSummaryModel> {

    Optional<BulkLoanSummaryModel> findByBatchId(String batchId);

    List<BulkLoanSummaryModel> findByBatchIdIn(List<String> batchIds);

    Optional<BulkLoanSummaryModel> findByBatchIdAndStatus(String batchId, String status);

    Page<BulkLoanSummaryModel> findAllByOrderByDateCreatedDesc(Pageable pageable);

    long countByStatus(String status);

    long countByStatusAndLoanType(String status, String loanType);

    long countByIsDeleted(Boolean isDeleted);

    long countByLoanTypeAndIsDeleted(String loanType, Boolean isDeleted);

    long countByStatusAndIsDeleted(String status, Boolean isDeleted);

    long countByStatusAndLoanTypeAndIsDeleted(String status, String loanType, Boolean isDeleted);

    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM BulkLoanSummaryModel b WHERE b.status = :status")
    BigDecimal sumTotalAmountByStatus(String status);

    @Query("SELECT COALESCE(SUM(b.totalCount), 0) FROM BulkLoanSummaryModel b")
    Long sumTotalCount();

    @Query("SELECT COALESCE(SUM(b.successfulCount), 0) FROM BulkLoanSummaryModel b")
    Long sumSuccessfulCount();

    @Query("SELECT COALESCE(SUM(b.failedCount), 0) FROM BulkLoanSummaryModel b")
    Long sumFailedCount();

    Optional<BulkLoanSummaryModel> findByBatchIdAndStatusAndLoanBookingTypeAndIsDeletedFalse(String batchId, String status, LoanBookingType loanBookingType);

    List<BulkLoanSummaryModel> findAllByStatusAndLoanBookingTypeAndIsDeletedFalse(String status, LoanBookingType loanBookingType);

    Optional<BulkLoanSummaryModel> findByFileIdAndLoanBookingTypeAndIsDeletedFalse(String fileId, LoanBookingType loanBookingType);
}
