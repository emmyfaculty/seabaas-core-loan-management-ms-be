package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateLoanModel;
import com.bazaratech.seabaas.dto.response.LoanSuggestionDto;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.LoanModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CorporateLoanRepository extends JpaRepository<CorporateLoanModel, UUID> {
    List<CorporateLoanModel> findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(UUID product, UUID id, RequestStatusEnum requestStatus);

    List<CorporateLoanModel> findByProductIdAndRequestStatusOrderByDateCreatedDesc(UUID product,RequestStatusEnum requestStatus);

    List<CorporateLoanModel> findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(UUID userId, LoanActivityState loanActivityState, RequestStatusEnum requestStatus);

    Optional<CorporateLoanModel> findByLoanId(UUID loanId);
    Optional<CorporateLoanModel> findByLoanIdAndIsLoanDraftAndRequestStatus(UUID loanId, boolean iDraft, RequestStatusEnum active);

    List<CorporateLoanModel> findByIsLoanDraftAndRequestStatus(boolean status, RequestStatusEnum active);
    Page<CorporateLoanModel> findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState loanActivityState, RequestStatusEnum active, Pageable pageable);

    Page<CorporateLoanModel> findAllByRequestStatus(Pageable pageable, RequestStatusEnum active);

    Page<CorporateLoanModel> findAllByLastModifiedDateBetweenAndRequestStatusOrderByDateCreatedDesc(Timestamp lastModifiedDate, Timestamp lastModifiedDate2, RequestStatusEnum requestStatus, Pageable pageable);

    Optional<CorporateLoanModel> findByLoanIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID loanId, LoanActivityState applicationStage, RequestStatusEnum active,boolean isLoanRequest);

    Optional<CorporateLoanModel> findByLoanIdAndRequestStatusAndIsLoanRequestAndIsLoanRecordOrderByDateCreatedDesc(UUID loanId, RequestStatusEnum requestStatusEnum, boolean isLoanRequest, boolean isLoanRecord);

    List<CorporateLoanModel> findAllByStatus(LoanStatus loanStatus);

    Page<CorporateLoanModel> findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(LoanActivityState loanActivityState, RequestStatusEnum status,boolean isLoanRequest, Pageable pageable);

    Page<CorporateLoanModel> findAll(Specification<CorporateLoanModel> spec, Pageable pageable);

    List<CorporateLoanModel> findAllByStatusAndDisburseMethod(LoanStatus status,DisbursementMethodEnum disbursementMethod);


    Page<CorporateLoanModel> findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(String acctNo, List<LoanStatus> statuses, RequestStatusEnum requestStatus, List<LoanActivityState> applicationStages, Pageable pageable);

@Query("SELECT new com.bazaratech.seabaas.dto.response.LoanSuggestionDto(l.productName, l.loanId) FROM LoanModel l WHERE " +
        "(LOWER(l.acctNo) LIKE CONCAT('%', LOWER(:acctNoOrCustomerName), '%') OR " +
        "LOWER(l.customerName) LIKE CONCAT('%', LOWER(:acctNoOrCustomerName), '%')) AND " +
        "l.isLoanRecord = :isLoanRecord")
    List<LoanSuggestionDto> findAllByAcctNoLikeOrCustomerNameLike(@Param("acctNoOrCustomerName") String acctNoOrCustomerName,
                                                                  @Param("isLoanRecord") boolean isLoanRecord);

    @Transactional
    @Modifying
    @Query(value = "update \"corporate_loans\" set picked=:pickedStatus, disbursed=:disbursedStatus where picked='Y' and disbursed='N'", nativeQuery = true)
    void requeueUndisbursedLoans(String pickedStatus, String disbursedStatus);

    List<CorporateLoanModel> findTop1000ByDisbursedAndPickedAndRetryCountLessThanEqualAndNextRetryTimeLessThanEqualAndIsLoanRequestAndApplicationStage(String disbursedStatus, String pickedStatus, long retryCount, long nextRetryTime, boolean isLoanRequest, LoanActivityState approved);
}
