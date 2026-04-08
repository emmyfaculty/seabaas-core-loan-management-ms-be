package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.dto.response.LoanSuggestionDto;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanRequestRepository extends JpaRepository<LoanRequestModel, UUID> {
    List<LoanRequestModel> findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(UUID product, UUID id, RequestStatusEnum requestStatus);

    List<LoanRequestModel> findByProductIdAndRequestStatusAndStatusNotOrderByDateCreatedDesc(UUID product, RequestStatusEnum requestStatus, LoanStatus status);
    List<LoanRequestModel> findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(UUID userId, LoanActivityState loanActivityState, RequestStatusEnum requestStatus);
    Optional<LoanRequestModel> findByLoanIdAndStatus(UUID id, LoanStatus status);

    //TODO: Ensure that it returns the newest items first in query results
    List<LoanRequestModel> findByLoanId(UUID loanId);
    List<LoanRequestModel> findByLoanIdAndLoanRequestTypeIn(UUID loanId, List<LoanRequestType> requestTypes);
    List<LoanRequestModel> findByRequestIdAndLoanRequestTypeIn(UUID requestId, List<LoanRequestType> requestTypes);
    List<LoanRequestModel> findByLoanIdAndLoanRequestTypeInAndApplicationStage(UUID loanId, List<LoanRequestType> requestTypes, LoanActivityState loanActivityState);
    List<LoanRequestModel> findByRequestIdAndRequestStatus(UUID loanId, RequestStatusEnum active);
    List<LoanRequestModel> findByRequestIdAndStatus(UUID loanRequestId, LoanStatus loanStatus);
    List<LoanRequestModel> findByRequestId(UUID loanRequestId);
    List<LoanRequestModel> findAllByRequestIdIn(List<UUID> requestIds);
    Optional<LoanRequestModel> findByLoanIdAndLoanRequestTypeAndApplicationStage(UUID loanId, LoanRequestType loanRequestType, LoanActivityState loanActivityState);
    Optional<LoanRequestModel> findByRequestIdAndLoanRequestTypeAndApplicationStage(UUID requestId, LoanRequestType loanRequestType, LoanActivityState loanActivityState);

    List<LoanRequestModel> findAllByCreditLineIdAndLoanRequestTypeAndLoanIdIsNull(UUID loanId, LoanRequestType loanRequestType);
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

    List<LoanRequestModel> findAllByStatusInAndLoanTypeNameIn(List<LoanStatus> statuses, List<String> loanTypes);

    Page<LoanRequestModel> findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(String acctNo, List<LoanStatus> statuses, RequestStatusEnum requestStatus, List<LoanActivityState> applicationStages, Pageable pageable);

    @Query("SELECT new co.peerless.seabaas.dto.response.LoanSuggestionDto(l.productName, l.loanId) FROM LoanModel l WHERE LOWER(l.acctNo) = LOWER(:acctNoOrLoanAccount) OR " +
            "LOWER(l.loanAccount) = LOWER(:acctNoOrLoanAccount)")
    List<LoanSuggestionDto> findAllByAcctNoOrLoanAccount(@Param("acctNoOrLoanAccount") String acctNoOrLoanAccount);

    Optional<LoanRequestModel> findByLoanAccount(String loanAccountNumber);

    Optional<LoanRequestModel> findById(UUID requestId);

    List<LoanRequestModel> findByCustomerIdAndRequestStatusAndIsLoanRequest(@NotNull String customerId, RequestStatusEnum requestStatus, boolean isLoanRequest);

    List<LoanRequestModel> findByInterestRateTypeAndRequestStatusAndStatusNotOrderByInterestRateTypeDesc(InterestRateTypeEnum interestRateType, RequestStatusEnum requestStatus, LoanStatus status);


    @Query("SELECT lr.productId, SUM(lr.principal) " +
            "FROM LoanRequestModel lr " +
            "WHERE lr.requestStatus = 'ACTIVE' AND lr.status = 'APPROVED'" +
            "GROUP BY lr.productId")
    List<Object[]> findPrincipalSumByProductId();

    Optional<LoanRequestModel> findByRequestIdAndLoanRequestTypeAndStatus(UUID requestId, LoanRequestType loanRequestType, LoanStatus loanStatus);


}
