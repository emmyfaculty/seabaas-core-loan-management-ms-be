package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.dto.ApplicationStageCountDto;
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
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanRepository extends JpaRepository<LoanModel, UUID> {
    List<LoanModel> findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(UUID product, UUID id, RequestStatusEnum requestStatus);

    List<LoanModel> findByProductIdAndRequestStatusOrderByDateCreatedDesc(UUID product,RequestStatusEnum requestStatus);

    List<LoanModel> findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(UUID userId, LoanActivityState loanActivityState, RequestStatusEnum requestStatus);

    Optional<LoanModel> findByLoanId(UUID loanId);
    Optional<LoanModel> findByLoanIdAndIsLoanDraftAndRequestStatus(UUID loanId, boolean iDraft, RequestStatusEnum active);

    List<LoanModel> findByIsLoanDraftAndRequestStatus(boolean status, RequestStatusEnum active);
    Page<LoanModel> findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState loanActivityState, RequestStatusEnum active, Pageable pageable);

    Page<LoanModel> findAllByRequestStatus(Pageable pageable, RequestStatusEnum active);

    Page<LoanModel> findAllByLastModifiedDateBetweenAndRequestStatusOrderByDateCreatedDesc(Timestamp lastModifiedDate, Timestamp lastModifiedDate2, RequestStatusEnum requestStatus, Pageable pageable);

    Optional<LoanModel> findByLoanIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID loanId, LoanActivityState applicationStage, RequestStatusEnum active,boolean isLoanRequest);

    Optional<LoanModel> findByLoanIdAndRequestStatusAndIsLoanRequestAndIsLoanRecordOrderByDateCreatedDesc(UUID loanId, RequestStatusEnum requestStatusEnum, boolean isLoanRequest, boolean isLoanRecord);

    List<LoanModel> findAllByStatus(LoanStatus loanStatus);

    Page<LoanModel> findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(LoanActivityState loanActivityState, RequestStatusEnum status,boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findAll(Specification<LoanModel> spec, Pageable pageable);

    List<LoanModel> findAllByStatusAndDisburseMethod(LoanStatus status,DisbursementMethodEnum disbursementMethod);

    @Query("SELECT new com.bazaratech.seabaas.dto.ApplicationStageCountDto(l.applicationStage, Count(l.applicationStage)) FROM LoanModel  l WHERE l.isLoanRequest = true GROUP BY l.applicationStage")
    List<ApplicationStageCountDto> countAllByApplicationStageWhereIsRequestIsTrue();

    Page<LoanModel> findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(String acctNo, List<LoanStatus> statuses, RequestStatusEnum requestStatus, List<LoanActivityState> applicationStages, Pageable pageable);

    @Transactional
    @Modifying
    @Query(value = "update \"loan\" set picked=:pickedStatus, disbursed=:disbursedStatus where picked='Y' and disbursed='N'", nativeQuery = true)
    void requeueUndisbursedLoans(String pickedStatus, String disbursedStatus);

    List<LoanModel> findTop1000ByDisbursedAndPickedAndRetryCountLessThanEqualAndNextRetryTimeLessThanEqualAndIsLoanRequestAndApplicationStage(String disbursedStatus, String pickedStatus, long retryCount, long nextRetryTime, boolean isLoanRequest, LoanActivityState approved);
}
