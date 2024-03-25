package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanFilterStatus;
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

    Page<LoanModel> findByApplicationStageOrderByApprovedDateDesc(LoanActivityState state, Pageable pageable);

    Optional<LoanModel> findByLoanId(UUID loanId);

    List<LoanModel> findByIsLoanDraftAndRequestStatus(boolean status, RequestStatusEnum active);
    List<LoanModel> findByApprovedByIdAndApplicationStageOrderByApprovedDateDesc(UUID userId, LoanActivityState loanActivityState);

    Page<LoanModel> findByApplicationStageAndRequestStatus(LoanActivityState loanActivityState, RequestStatusEnum active, Pageable pageable);
    Page<LoanModel> findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreated(UUID userId, LoanFilterStatus loanStatus, RequestStatusEnum requestStatus, Pageable pageable);

    Page<LoanModel> findByCreatedByIdOrApprovedByIdOrApplicationStageAndRequestStatusOrderByDateCreatedDesc(UUID userId,UUID approverId, LoanActivityState loanStatus, RequestStatusEnum requestStatus, Pageable pageable);

    Page<LoanModel> findAllByRequestStatus(Pageable pageable, RequestStatusEnum active);
    Page<LoanModel> findAllByRequestStatusOrApplicationStageAndRequestStatusOrderByDateCreated(RequestStatusEnum active, LoanActivityState activityState,RequestStatusEnum statusEnum, Pageable pageable);
    Page<LoanModel> findAllByApproverAndApplicationStageAndRequestStatusOrderByDateCreated(String approver,LoanActivityState loanActivityState, RequestStatusEnum status,Pageable pageable);
    Page<LoanModel> findAllByApplicationStageAndRequestStatusOrderByDateCreated(LoanActivityState loanActivityState, RequestStatusEnum status, Pageable pageable);
    Page<LoanModel> findAllByLastModifiedDateBetweenAndRequestStatus(Timestamp lastModifiedDate, Timestamp lastModifiedDate2, RequestStatusEnum requestStatus, Pageable pageable);

    Optional<LoanModel> findByLoanIdAndApplicationStageAndRequestStatus(UUID loanId, LoanActivityState applicationStage, RequestStatusEnum active);

    Optional<LoanModel> findByLoanIdAndRequestStatus(UUID loanId, RequestStatusEnum requestStatusEnum);

    List<LoanModel> findAllByStatus(LoanStatus loanStatus);

    Page<LoanModel> findAllByApproverBranchAndRequestStatusOrderByDateCreated(String branch,RequestStatusEnum requestStatusEnum, Pageable pageable);

    Page<LoanModel> findDistinctByCreatedByIdOrApprovedByIdOrApproverBranchOrApplicationStageAndRequestStatusOrderByDateCreated(UUID initiator, UUID approverId, String branch, LoanActivityState activityState, RequestStatusEnum active,Pageable pageable);
}
