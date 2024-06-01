package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.dto.response.LoanSuggestionDto;
import com.bazaratech.seabaas.enums.*;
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
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanRepository extends JpaRepository<LoanModel, UUID> {
    List<LoanModel> findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(UUID product, UUID id, RequestStatusEnum requestStatus);

    List<LoanModel> findByProductIdAndRequestStatusOrderByDateCreatedDesc(UUID product,RequestStatusEnum requestStatus);

    List<LoanModel> findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(UUID userId, LoanActivityState loanActivityState, RequestStatusEnum requestStatus);
    Optional<LoanModel> findByLoanIdAndStatus(UUID id, LoanStatus status);
    Optional<LoanModel> findByLoanId(UUID loanId);
    Optional<LoanModel> findByLoanIdAndRequestStatus(UUID loanId, RequestStatusEnum active);

    List<LoanModel> findByIsLoanDraftAndRequestStatus(boolean status, RequestStatusEnum active);
    Page<LoanModel> findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState loanActivityState, RequestStatusEnum active, Pageable pageable);

    Page<LoanModel> findAllByRequestStatus(Pageable pageable, RequestStatusEnum active);

    Page<LoanModel> findAllByLastModifiedDateBetweenAndRequestStatusAndLoanTypeNameInOrderByDateCreatedDesc(Timestamp lastModifiedDate, Timestamp lastModifiedDate2, RequestStatusEnum requestStatus, Pageable pageable, Collection<String> loanTypes);

    Optional<LoanModel> findByLoanIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID loanId, LoanActivityState applicationStage, RequestStatusEnum active,boolean isLoanRequest);

    Optional<LoanModel> findByLoanIdAndRequestStatusAndIsLoanRequestAndIsLoanRecordOrderByDateCreatedDesc(UUID loanId, RequestStatusEnum requestStatusEnum, boolean isLoanRequest, boolean isLoanRecord);

    List<LoanModel> findAllByStatus(LoanStatus loanStatus);

    List<LoanModel> findAllByStatusAndLoanTypeName(LoanStatus loanStatus, String loanType);

    Page<LoanModel> findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(LoanActivityState loanActivityState, RequestStatusEnum status,boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findAll(Specification<LoanModel> spec, Pageable pageable);

    List<LoanModel> findAllByStatusAndDisburseMethod(LoanStatus status, DisbursementMethodEnum disbursementMethod);

    List<LoanModel> findAllByStatusInAndDisburseMethodAndLoanTypeName(List<LoanStatus> status, DisbursementMethodEnum disbursementMethod, String loanType);

    List<LoanModel> findAllByStatusInAndLoanTypeNameIn(List<LoanStatus> statuses, List<String> loanTypes);

    Page<LoanModel> findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(String acctNo, List<LoanStatus> statuses, RequestStatusEnum requestStatus, List<LoanActivityState> applicationStages, Pageable pageable);
    Page<LoanModel> findAllByCustomerIdAndStatusInAndRequestStatusAndApplicationStageIn(String customerId, List<LoanStatus> statuses, RequestStatusEnum requestStatus, List<LoanActivityState> applicationStages, Pageable pageable);
    Page<LoanModel> findAllByCustomerId(String customerId, Pageable pageable);

    @Query("SELECT new com.bazaratech.seabaas.dto.response.LoanSuggestionDto(l.productName, l.loanId) FROM LoanModel l WHERE " +
        "(LOWER(l.acctNo) LIKE CONCAT('%', LOWER(:acctNoOrCustomerName), '%') OR " +
        "LOWER(l.customerName) LIKE CONCAT('%', LOWER(:acctNoOrCustomerName), '%')) AND " +
        "l.isLoanRecord = :isLoanRecord")
    List<LoanSuggestionDto> findAllByAcctNoLikeOrCustomerNameLike(@Param("acctNoOrCustomerName") String acctNoOrCustomerName,
                                                                  @Param("isLoanRecord") boolean isLoanRecord);

    @Transactional
    @Modifying
    @Query("UPDATE LoanModel l SET l.status = :loanStatus WHERE l.loanId = :loanId ")
    int updateLoanStatus(@Param("loanStatus") LoanStatus loanStatus, @Param("loanId") UUID loanId);

    @Transactional
    @Modifying
    @Query(value = "update \"loan\" set picked=:pickedStatus, disbursed=:disbursedStatus where picked='Y' and disbursed='N'", nativeQuery = true)
    void requeueUndisbursedLoans(String pickedStatus, String disbursedStatus);

    List<LoanModel> findTop1000ByDisbursedAndPickedAndRetryCountLessThanEqualAndNextRetryTimeLessThanEqualAndIsLoanRequestAndApplicationStage(String disbursedStatus, String pickedStatus, long retryCount, long nextRetryTime, boolean isLoanRequest, LoanActivityState approved);

    Optional<LoanModel> findByLoanAccount(String loanAccountNumber);

}
