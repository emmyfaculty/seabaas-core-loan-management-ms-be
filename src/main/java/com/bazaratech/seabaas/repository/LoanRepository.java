package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.LoanModel;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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

    List<LoanModel> findByIsLoanDraftAndRequestStatus(boolean status, RequestStatusEnum active);
    Page<LoanModel> findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState loanActivityState, RequestStatusEnum active, Pageable pageable);

    Page<LoanModel> findAllByRequestStatus(Pageable pageable, RequestStatusEnum active);

    Page<LoanModel> findAllByLastModifiedDateBetweenAndRequestStatusOrderByDateCreatedDesc(Timestamp lastModifiedDate, Timestamp lastModifiedDate2, RequestStatusEnum requestStatus, Pageable pageable);

    Optional<LoanModel> findByLoanIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID loanId, LoanActivityState applicationStage, RequestStatusEnum active,boolean isLoanRequest);

    Optional<LoanModel> findByLoanIdAndRequestStatusAndIsLoanRequestAndIsLoanRecordOrderByDateCreatedDesc(UUID loanId, RequestStatusEnum requestStatusEnum, boolean isLoanRequest, boolean isLoanRecord);

    List<LoanModel> findAllByStatus(LoanStatus loanStatus);

    Page<LoanModel> findDistinctByCreatedByIdOrApprovedByIdOrApproverBranchOrApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(UUID initiator, UUID approverId, String branch, LoanActivityState activityState, RequestStatusEnum active,boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(LoanActivityState loanActivityState, RequestStatusEnum status,boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findAll(Specification<LoanModel> spec, Pageable pageable);

    List<LoanModel> findAllByStatusAndDisburseMethod(LoanStatus status,DisbursementMethodEnum disbursementMethod);
}
