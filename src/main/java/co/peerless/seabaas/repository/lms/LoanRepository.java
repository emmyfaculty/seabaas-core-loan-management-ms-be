package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.dto.LoanAccrualData;
import co.peerless.seabaas.dto.response.LoanSuggestionDto;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.model.lms.LoanModel;
import jakarta.validation.constraints.NotNull;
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
    List<LoanModel> findByProductIdAndRequestStatusAndStatusNotOrderByDateCreatedDesc(UUID product,RequestStatusEnum requestStatus, LoanStatus status);

    List<LoanModel> findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(UUID userId, LoanActivityState loanActivityState, RequestStatusEnum requestStatus);
    Optional<LoanModel> findByLoanIdAndStatus(UUID id, LoanStatus status);
    Optional<LoanModel> findByLoanId(UUID loanId);
    List<LoanModel> findAllByProductIdAndAcctNoAndIsCreditLineAndStatusIn(UUID productId, String primaryAccountNo, boolean isCreditLine, List<LoanStatus> statusList);
    Optional<LoanModel> findByLoanIdAndLoanRequestTypeAndLoanTypeName(UUID loanId, LoanRequestType loanRequestType, LoanTypesEnum loanTypesEnum);
    Optional<LoanModel> findByLoanIdAndRequestStatus(UUID loanId, RequestStatusEnum active);

    List<LoanModel> findByIsLoanDraftAndRequestStatus(boolean status, RequestStatusEnum active);
    Page<LoanModel> findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState loanActivityState, RequestStatusEnum active, Pageable pageable);

    List<LoanModel> findAllByCreditLineId(UUID loanId);

    Page<LoanModel> findAllByRequestStatus(Pageable pageable, RequestStatusEnum active);

    Page<LoanModel> findAllByLastModifiedDateBetweenAndRequestStatusAndLoanTypeNameInOrderByDateCreatedDesc(Timestamp lastModifiedDate, Timestamp lastModifiedDate2, RequestStatusEnum requestStatus, Pageable pageable, Collection<String> loanTypes);

    Optional<LoanModel> findByLoanIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(UUID loanId, LoanActivityState applicationStage, RequestStatusEnum active,boolean isLoanRequest);

    Optional<LoanModel> findByLoanIdAndRequestStatusAndIsLoanRequestAndIsLoanRecordOrderByDateCreatedDesc(UUID loanId, RequestStatusEnum requestStatusEnum, boolean isLoanRequest, boolean isLoanRecord);

    List<LoanModel> findAllByStatus(LoanStatus loanStatus);

    List<LoanModel> findAll();

    @Query(value = "SELECT COUNT(loanId) FROM LoanModel where status = :loanStatus")
    long countLoansByStatus(LoanStatus loanStatus);


    List<LoanModel> findAllByStatusAndLoanTypeName(LoanStatus loanStatus, String loanType);

    Page<LoanModel> findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(LoanActivityState loanActivityState, RequestStatusEnum status,boolean isLoanRequest, Pageable pageable);

    Page<LoanModel> findAll(Specification<LoanModel> spec, Pageable pageable);

    List<LoanModel> findAllByStatusAndDisburseMethod(LoanStatus status, DisbursementMethodEnum disbursementMethod);

    List<LoanModel> findAllByStatusInAndDisburseMethodAndLoanTypeName(List<LoanStatus> status, DisbursementMethodEnum disbursementMethod, String loanType);

    List<LoanModel> findAllByStatusInAndLoanTypeNameIn(List<LoanStatus> statuses, List<String> loanTypes);

    Page<LoanModel> findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(String acctNo, List<LoanStatus> statuses, RequestStatusEnum requestStatus, List<LoanActivityState> applicationStages, Pageable pageable);
    Page<LoanModel> findAllByCustomerIdAndStatusInAndRequestStatusAndApplicationStageIn(String customerId, List<LoanStatus> statuses, RequestStatusEnum requestStatus, List<LoanActivityState> applicationStages, Pageable pageable);

    List<LoanModel> findAllByCustomerIdAndStatusInAndRequestStatusAndApplicationStageIn(
            String customerId,
            List<LoanStatus> status,
            RequestStatusEnum requestStatus,
            List<LoanActivityState> applicationStage
    );
    Page<LoanModel> findAllByCustomerId(String customerId, Pageable pageable);

    @Query("SELECT new co.peerless.seabaas.dto.response.LoanSuggestionDto(l.productName, l.loanId) FROM LoanModel l WHERE LOWER(l.acctNo) = LOWER(:acctNoOrLoanAccount) OR " +
        "LOWER(l.loanAccount) = LOWER(:acctNoOrLoanAccount)")
    List<LoanSuggestionDto> findAllByAcctNoOrLoanAccount(@Param("acctNoOrLoanAccount") String acctNoOrLoanAccount);

    @Transactional
    @Modifying
    @Query("UPDATE LoanModel l SET l.status = :loanStatus WHERE l.loanId = :loanId ")
    int updateLoanStatus(@Param("loanStatus") LoanStatus loanStatus, @Param("loanId") UUID loanId);

    Optional<LoanModel> findByLoanAccount(String loanAccountNumber);

    List<LoanModel> findByCustomerIdAndRequestStatusAndIsLoanRecord(@NotNull String customerId, RequestStatusEnum requestStatus, Boolean isLoanRecord);

    List<LoanModel> findByInterestRateTypeAndRequestStatusOrderByInterestRateTypeDesc(InterestRateTypeEnum interestRateType, RequestStatusEnum requestStatus);

    @Query("SELECT c FROM LoanModel c WHERE c.status IN :includedStatuses")
    List<LoanModel> findByStatusIn(@Param("includedStatuses") List<String> includedStatuses);

    List<LoanModel> findByLoanAccountIn(List<String> loanAccounts);

    List<LoanModel> findByLoanAccountInAndStatus(List<String> loanAccounts, LoanStatus status);

    @Query("FROM LoanModel l WHERE l.loanAccount = :loanAccount AND l.status = :status")
    Optional<LoanModel> findByLoanAccountAndStatus(@Param("loanAccount") String loanAccount, @Param("status") LoanStatus status);

    @Query("SELECT l FROM LoanModel l WHERE l.status = :status order by l.dateCreated desc")
    Page<LoanModel> findAllByStatusPaginated(@Param("status") LoanStatus status, Pageable pageable);


    @Query("SELECT l FROM LoanModel l WHERE l.status = :status AND l.id = :id ORDER BY l.dateCreated DESC")
    Page<LoanModel> findAllByStatusAndIdPaginated(@Param("status") LoanStatus status, @Param("id") UUID id, Pageable pageable);



    @Query("SELECT new co.peerless.seabaas.dto.LoanAccrualData(l.productName, l.loanId) FROM LoanModel l WHERE l.status = :status")
    List<LoanAccrualData> findByStatus(@Param("status") LoanStatus status);



//    @Query(value = "SELECT a.lm_loan_account, a.lm_id, a.lm_interest_rate,  a.lm_currency, b.lm_id, b.lm_due_date " +
//            "FROM lm_loan a " +
//            "LEFT JOIN lm_loan_repayment_schedule b " +
//            "ON a.lm_id = b.lm_loan_id",
//            countQuery = "SELECT COUNT(DISTINCT a.lm_id)FROM lm_loan a LEFT JOIN lm_loan_repayment_schedule b ON a.lm_id = b.lm_loan_id",
//            nativeQuery = true)
//    Page<Object[]> fetchLoanAndRepaymentDetails(Pageable pageable);


    @Query(value = "SELECT lm_loan_account, lm_id, lm_interest_rate, lm_currency FROM lm_loan",
            countQuery = "SELECT COUNT(*) FROM lm_loan",
            nativeQuery = true)
    Page<Object[]> fetchLoanAndRepaymentDetails(Pageable pageable);





    @Query(value = "SELECT a.lm_loan_account, a.lm_id, a.lm_interest_rate, a.lm_currency " +
            "FROM lm_loan a",
            countQuery = "SELECT COUNT(*) FROM lm_loan a",
            nativeQuery = true)
    Page<Object[]> fetchLoanDetails(Pageable pageable);

    @Query("SELECT l FROM LoanModel l WHERE l.loanAccount = :loanAccount")
    LoanModel findByLoanAccountNumber(@Param("loanAccount") String loanAccount);

    Optional<LoanModel> findByLoanIdAndStatusIn(UUID loanId, List<LoanStatus> list);


    @Query("SELECT l.loanAccount FROM LoanModel l WHERE l.productId = :productId ")
    List<String> findAllLoanAccountNumbersByProductId(UUID productId);

    Page<LoanModel> findAllByStatusInAndRequestStatusAndApplicationStageIn(List<LoanStatus> loanStatuses,
                                                                           RequestStatusEnum requestStatusEnum,
                                                                           List<LoanActivityState> loanActivityStates,
                                                                           Pageable pageable);


}
