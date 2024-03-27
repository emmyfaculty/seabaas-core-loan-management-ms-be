package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.LoanModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    List<LoanModel> findByCreatedByIdAndApplicationStageAndRequestStatus(UUID userId, LoanActivityState loanActivityState, RequestStatusEnum requestStatus);

    Page<LoanModel> findByApplicationStageAndIsLoanRecordOrderByApprovedDateDesc(LoanActivityState state, Pageable pageable, boolean isLoanRecord);

    Optional<LoanModel> findByLoanId(UUID loanId);

    List<LoanModel> findByIsLoanDraftAndRequestStatus(boolean status, RequestStatusEnum active);
    Page<LoanModel> findByApprovedByIdAndIsLoanRecordOrderByApprovedDateDesc(UUID userId, boolean isLoanRecord, Pageable pageable);
    Page<LoanModel> findByApprovedByIdAndApplicationStageAndIsLoanRecordOrderByApprovedDateDesc(UUID userId, LoanActivityState loanActivityState, boolean isLoanRecord, Pageable pageable);
    Page<LoanModel> findByRequestStatusAndIsLoanRecordOrderByApprovedDateDesc(RequestStatusEnum active, boolean isLoanRecord, Pageable pageable);

    Page<LoanModel> findByApplicationStageAndRequestStatus(LoanActivityState loanActivityState, RequestStatusEnum active, Pageable pageable);

    Page<LoanModel> findAllByRequestStatus(Pageable pageable, RequestStatusEnum active);

    Page<LoanModel> findAllByLastModifiedDateBetweenAndRequestStatus(Timestamp lastModifiedDate, Timestamp lastModifiedDate2, RequestStatusEnum requestStatus, Pageable pageable);

    Optional<LoanModel> findByLoanIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID loanId, LoanActivityState applicationStage, RequestStatusEnum active,boolean isLoanRequest);

    Optional<LoanModel> findByLoanIdAndRequestStatusAndIsLoanRequest(UUID loanId, RequestStatusEnum requestStatusEnum,boolean isLoanRequest);

    List<LoanModel> findAllByStatus(LoanStatus loanStatus);

    Page<LoanModel> findAllByApproverBranchAndRequestStatusAndIsLoanRequestOrderByDateCreated(String branch, RequestStatusEnum requestStatusEnum, boolean isLoanRequest,Pageable pageable);

    Page<LoanModel> findDistinctByCreatedByIdOrApprovedByIdOrApproverBranchOrApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(UUID initiator, UUID approverId, String branch, LoanActivityState activityState, RequestStatusEnum active,boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findByCreatedByIdAndApplicationStageAndRequestStatusAndIsLoanRecordOrderByDateCreatedDesc(UUID userId, LoanActivityState loanStatus, RequestStatusEnum requestStatusEnum, boolean isLoanRecord, Pageable pageable);

    Page<LoanModel> findAllByRequestStatusAndIsLoanRecordOrderByDateCreatedDesc(RequestStatusEnum active, boolean isLoanRecord, Pageable pageable);
    Page<LoanModel> findAllByApplicationStageAndRequestStatusAndIsLoanRecordOrderByDateCreatedDesc(LoanActivityState loanStatus,RequestStatusEnum active, boolean isLoanRecord, Pageable pageable);


    Page<LoanModel> findByCreatedByIdOrApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID userId, LoanActivityState loanStatus, RequestStatusEnum requestStatus, boolean isLoanRequest, Pageable pageable);
    Page<LoanModel> findByCreatedByIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID userId, LoanActivityState loanStatus, RequestStatusEnum request, boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findByRequestStatusAndIsLoanRequestOrderByDateCreated(RequestStatusEnum active, boolean isLoanRequest, Pageable pageable);
    Page<LoanModel> findAllByRequestStatusAndApplicationStageAndIsLoanRequestOrderByDateCreated(RequestStatusEnum active, LoanActivityState activityState, boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findAllByApproverAndRequestStatusAndIsLoanRequestOrderByDateCreated(String approver, RequestStatusEnum status, boolean isLoanRequest, Pageable pageable);
    Page<LoanModel> findAllByApproverAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(String approver, LoanActivityState loanState, RequestStatusEnum requestStatusEnum, boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findAllByRequestStatusAndIsLoanRequestOrderByDateCreated(RequestStatusEnum status,boolean isLoanRequest, Pageable pageable);
    Page<LoanModel> findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(LoanActivityState loanActivityState, RequestStatusEnum status,boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findByCreatedByIdAndRequestStatusAndIsLoanRecordOrderByDateCreatedDesc(UUID userId, RequestStatusEnum request, boolean isLoanRecord, Pageable pageable);
}
