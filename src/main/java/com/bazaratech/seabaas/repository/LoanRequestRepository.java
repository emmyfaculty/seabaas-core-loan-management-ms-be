package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.dto.response.LoanSuggestionDto;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.LoanRequestModel;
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
public interface LoanRequestRepository extends JpaRepository<LoanRequestModel, UUID> {
    List<LoanRequestModel> findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(UUID product, UUID id, RequestStatusEnum requestStatus);

    List<LoanRequestModel> findByProductIdAndRequestStatusOrderByDateCreatedDesc(UUID product,RequestStatusEnum requestStatus);

    List<LoanRequestModel> findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(UUID userId, LoanActivityState loanActivityState, RequestStatusEnum requestStatus);
    Optional<LoanRequestModel> findByLoanIdAndStatus(UUID id, LoanStatus status);
    Optional<LoanRequestModel> findByLoanId(UUID loanId);
    Optional<LoanRequestModel> findByRequestIdAndRequestStatus(UUID loanId, RequestStatusEnum active);
    Optional<LoanRequestModel> findByRequestIdAndStatus(UUID loanRequestId, LoanStatus loanStatus);
    Optional<LoanRequestModel> findByRequestId(UUID loanRequestId);

    List<LoanRequestModel> findByIsLoanDraftAndRequestStatus(boolean status, RequestStatusEnum active);
    Page<LoanRequestModel> findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState loanActivityState, RequestStatusEnum active, Pageable pageable);

    Page<LoanRequestModel> findAllByRequestStatus(Pageable pageable, RequestStatusEnum active);

    Page<LoanRequestModel> findAllByLastModifiedDateBetweenAndRequestStatusAndLoanTypeNameInOrderByDateCreatedDesc(Timestamp lastModifiedDate, Timestamp lastModifiedDate2, RequestStatusEnum requestStatus, Pageable pageable, Collection<String> loanTypes);

    Optional<LoanRequestModel> findByRequestIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID loanId, LoanActivityState applicationStage, RequestStatusEnum active, boolean isLoanRequest);

    Optional<LoanRequestModel> findByRequestIdAndRequestStatusAndIsLoanRequestAndIsLoanRecordOrderByDateCreatedDesc(UUID loanId, RequestStatusEnum requestStatusEnum, boolean isLoanRequest, boolean isLoanRecord);

    List<LoanRequestModel> findAllByStatus(LoanStatus loanStatus);

    List<LoanRequestModel> findAllByStatusAndLoanTypeName(LoanStatus loanStatus, String loanType);

    Page<LoanRequestModel> findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(LoanActivityState loanActivityState, RequestStatusEnum status,boolean isLoanRequest, Pageable pageable);

    Page<LoanRequestModel> findAll(Specification<LoanRequestModel> spec, Pageable pageable);

    List<LoanRequestModel> findAllByStatusAndDisburseMethod(LoanStatus status, DisbursementMethodEnum disbursementMethod);

    List<LoanRequestModel> findAllByStatusInAndDisburseMethodAndLoanTypeName(List<LoanStatus> status, DisbursementMethodEnum disbursementMethod, String loanType);

    List<LoanRequestModel> findAllByStatusInAndLoanTypeNameIn(List<LoanStatus> statuses, List<LoanTypesEnum> loanTypes);

    Page<LoanRequestModel> findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(String acctNo, List<LoanStatus> statuses, RequestStatusEnum requestStatus, List<LoanActivityState> applicationStages, Pageable pageable);

    @Query("SELECT new com.bazaratech.seabaas.dto.response.LoanSuggestionDto(l.productName, l.requestId) FROM LoanRequestModel l WHERE " +
            "(LOWER(l.acctNo) LIKE CONCAT('%', LOWER(:acctNoOrCustomerName), '%') OR " +
            "LOWER(l.customerName) LIKE CONCAT('%', LOWER(:acctNoOrCustomerName), '%')) AND " +
            "l.isLoanRecord = :isLoanRecord")
    List<LoanSuggestionDto> findAllByAcctNoLikeOrCustomerNameLike(@Param("acctNoOrCustomerName") String acctNoOrCustomerName,
                                                                  @Param("isLoanRecord") boolean isLoanRecord);

    @Transactional
    @Modifying
    @Query("UPDATE LoanRequestModel l SET l.status = :loanStatus WHERE l.requestId = :loanId ")
    int updateLoanStatus(@Param("loanStatus") LoanStatus loanStatus, @Param("loanId") UUID loanId);

    @Transactional
    @Modifying
    @Query(value = "update \"loan_request\" set picked=:pickedStatus, disbursed=:disbursedStatus where picked='Y' and disbursed='N'", nativeQuery = true)
    void requeueUndisbursedLoans(String pickedStatus, String disbursedStatus);

    List<LoanRequestModel> findTop1000ByDisbursedAndPickedAndRetryCountLessThanEqualAndNextRetryTimeLessThanEqualAndIsLoanRequestAndApplicationStage(String disbursedStatus, String pickedStatus, long retryCount, long nextRetryTime, boolean isLoanRequest, LoanActivityState approved);

    Optional<LoanRequestModel> findByLoanAccount(String loanAccountNumber);

    Optional<LoanRequestModel> findById(UUID requestId);
}

