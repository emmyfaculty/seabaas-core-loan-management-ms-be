package com.bazaratech.seabaas.model.lms.criteriaquery;

import com.bazaratech.seabaas.dto.ApplicationStageCountDto;
import com.bazaratech.seabaas.dto.PerformanceClassificationCountDto;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRequestModel;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class ApplicationStageCountCriteria {

    @PersistenceContext
    private EntityManager entityManager;


    public List<ApplicationStageCountDto> countAllByApplicationStage(UUID initiatedByOrCreatedByMe, UUID sentToOrApprovedByMe, String branch,
                                                                     Boolean isRequest, Boolean isRecord, String loanProductType) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<ApplicationStageCountDto> cq = cb.createQuery(ApplicationStageCountDto.class);
        Root<?> loan = null;
        if (isRecord != null && isRecord) {
            loan = cq.from(LoanModel.class);
        }
        if (isRequest != null && isRequest) {
            loan = cq.from(LoanRequestModel.class);
        }

        // Construct select with constructor expression
        cq.select(cb.construct(
                ApplicationStageCountDto.class,
                loan.get("applicationStage"),
                cb.count(loan.get("applicationStage"))
        ));

        // Build where conditions dynamically
        List<Predicate> predicates = new ArrayList<>();
        if (initiatedByOrCreatedByMe != null) {
            predicates.add(cb.equal(loan.get("createdById"), initiatedByOrCreatedByMe));
        }
        if (sentToOrApprovedByMe != null) {
            predicates.add(cb.equal(loan.get("reviewedById"), sentToOrApprovedByMe));
        }
        if (branch != null && Boolean.TRUE.equals(isRecord)) {
            predicates.add(cb.equal(loan.get("reviewerBranch"), branch));
        }
        if (isRequest != null) {
            predicates.add(cb.equal(loan.get("isLoanRequest"), isRequest));
        }
        if (isRecord != null) {
            predicates.add(cb.equal(loan.get("isLoanRecord"), isRecord));
        }

        // Filter by loanProductType
        if (loanProductType != null && !loanProductType.isEmpty()) {
            Predicate loanTypeNamePredicate;
            if (loanProductType.equals("Individual")) {
                loanTypeNamePredicate = cb.or(
                        cb.equal(loan.get("loanTypeName"), "Individual"),
                        cb.isNull(loan.get("loanTypeName"))
                );
            } else {
                loanTypeNamePredicate = cb.equal(loan.get("loanTypeName"), loanProductType);
            }
            predicates.add(loanTypeNamePredicate);
        }

        // Add condition to exclude specific performance categories
        if (isRecord != null && isRecord) {
            Predicate excludeSpecificCategories = cb.and(
                    cb.notEqual(loan.get("performanceCategoryGroup"), "Performing"),
                    cb.notEqual(loan.get("performanceCategoryGroup"), "NonPerforming"),
                    cb.notEqual(loan.get("performanceCategoryGroup"), "Overdraft"),
                    cb.notEqual(loan.get("performanceCategoryGroup"), "Closed")
            );
            // Add the exclusion predicate to the list of predicates
            predicates.add(excludeSpecificCategories);


            Predicate onlyNullPerformanceCategoryGroup = cb.isNull(loan.get("performanceCategoryGroup"));
            // Add the predicate to the list of predicates
            predicates.add(onlyNullPerformanceCategoryGroup);
        }

        cq.where(cb.and(predicates.toArray(new Predicate[0])));
        cq.groupBy(loan.get("applicationStage"));

        return entityManager.createQuery(cq).getResultList();
    }
    public List<PerformanceClassificationCountDto> countAllByPerformanceClassification(UUID initiatedByOrCreatedByMe, UUID sentToOrApprovedByMe, String branch,
                                                                                       Boolean isRequest, Boolean isRecord, String loanProductType) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<PerformanceClassificationCountDto> cq = cb.createQuery(PerformanceClassificationCountDto.class);
        Root<?> loan = null;
        if (isRecord != null && isRecord) {
            loan = cq.from(LoanModel.class);
        }
        if (isRequest != null && isRequest) {
            loan = cq.from(LoanRequestModel.class);
        }

        // Construct select with constructor expression
        cq.select(cb.construct(
                        PerformanceClassificationCountDto.class,
                        loan.get("performanceCategoryGroup"),
                        //cb.coalesce(loan.get("performanceCategoryGroup"), "Others"),
                        cb.count(loan.get("performanceCategoryGroup"))
                ))
                .groupBy(loan.get("performanceCategoryGroup"));

        // Build where conditions dynamically
        List<Predicate> predicates = new ArrayList<>();
        if (initiatedByOrCreatedByMe != null) {
            predicates.add(cb.equal(loan.get("createdById"), initiatedByOrCreatedByMe));
        }
        if (sentToOrApprovedByMe != null) {
            predicates.add(cb.equal(loan.get("reviewedById"), sentToOrApprovedByMe));
        }
        if (branch != null && Boolean.TRUE.equals(isRecord)) {
            predicates.add(cb.equal(loan.get("reviewerBranch"), branch));
        }
        if (isRequest != null) {
            predicates.add(cb.equal(loan.get("isLoanRequest"), isRequest));
        }
        if (isRecord != null) {
            predicates.add(cb.equal(loan.get("isLoanRecord"), isRecord));
        }

        // Filter by loanProductType
        if (loanProductType != null && !loanProductType.isEmpty()) {
            Predicate loanTypeNamePredicate;
            if (loanProductType.equals("Individual")) {
                loanTypeNamePredicate = cb.or(
                        cb.equal(loan.get("loanTypeName"), "Individual"),
                        cb.isNull(loan.get("loanTypeName"))
                );
            } else {
                loanTypeNamePredicate = cb.equal(loan.get("loanTypeName"), loanProductType);
            }
            predicates.add(loanTypeNamePredicate);
        }

        cq.where(cb.and(predicates.toArray(new Predicate[0])));
        cq.groupBy(loan.get("performanceCategoryGroup"));

        return entityManager.createQuery(cq).getResultList();
    }
    public List<ApplicationStageCountDto> countAllByApplicationStageAndInitiatorBranch(UUID initiatedByOrCreatedByMe, UUID sentToOrApprovedByMe, String branch,
                                                                     Boolean isRequest, Boolean isRecord, String loanProductType) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<ApplicationStageCountDto> cq = cb.createQuery(ApplicationStageCountDto.class);
        Root<?> loan = null;
        if (isRecord != null && isRecord) {
            loan = cq.from(LoanModel.class);
        }
        if (isRequest != null && isRequest) {
            loan = cq.from(LoanRequestModel.class);
        }

        // Construct select with constructor expression
        cq.select(cb.construct(
                ApplicationStageCountDto.class,
                loan.get("applicationStage"),
                cb.count(loan.get("applicationStage"))
        ));

        // Build where conditions dynamically
        List<Predicate> predicates = new ArrayList<>();
        if (initiatedByOrCreatedByMe != null) {
            predicates.add(cb.equal(loan.get("createdById"), initiatedByOrCreatedByMe));
        }
        if (sentToOrApprovedByMe != null) {
            predicates.add(cb.equal(loan.get("reviewedById"), sentToOrApprovedByMe));
        }

        if (branch != null) {
            predicates.add(cb.equal(loan.get("initiatorBranch"), branch));
        }
        if (isRequest != null) {
            predicates.add(cb.equal(loan.get("isLoanRequest"), isRequest));
        }
        if (isRecord != null) {
            predicates.add(cb.equal(loan.get("isLoanRecord"), isRecord));
        }

        // Filter by loanProductType
        if (loanProductType != null && !loanProductType.isEmpty()) {
            Predicate loanTypeNamePredicate;
            if (loanProductType.equals("Individual")) {
                loanTypeNamePredicate = cb.or(
                        cb.equal(loan.get("loanTypeName"), "Individual"),
                        cb.isNull(loan.get("loanTypeName"))
                );
            } else {
                loanTypeNamePredicate = cb.equal(loan.get("loanTypeName"), loanProductType);
            }
            predicates.add(loanTypeNamePredicate);
        }
        // Add condition to exclude specific performance categories
        Predicate excludeSpecificCategories = cb.and(
                cb.notEqual(loan.get("performanceCategoryGroup"), "Performing"),
                cb.notEqual(loan.get("performanceCategoryGroup"), "NonPerforming"),
                cb.notEqual(loan.get("performanceCategoryGroup"), "Overdraft"),
                cb.notEqual(loan.get("performanceCategoryGroup"), "Closed")
        );

        // Add the exclusion predicate to the list of predicates
        predicates.add(excludeSpecificCategories);

        cq.where(cb.and(predicates.toArray(new Predicate[0])));
        cq.groupBy(loan.get("applicationStage"));

        return entityManager.createQuery(cq).getResultList();
    }
    public List<PerformanceClassificationCountDto> countAllByPerformanceClassificationAndInitiatorBranch(UUID initiatedByOrCreatedByMe, UUID sentToOrApprovedByMe, String branch,
                                                                     Boolean isRequest, Boolean isRecord, String loanProductType) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<PerformanceClassificationCountDto> cq = cb.createQuery(PerformanceClassificationCountDto.class);
        Root<?> loan = null;
        if (isRecord != null && isRecord) {
            loan = cq.from(LoanModel.class);
        }
        if (isRequest != null && isRequest) {
            loan = cq.from(LoanRequestModel.class);
        }

        // Construct select with constructor expression
        cq.select(cb.construct(
                        PerformanceClassificationCountDto.class,
                        loan.get("performanceCategoryGroup"),
                        //cb.coalesce(loan.get("performanceCategoryGroup"), "Others"),
                        cb.count(loan.get("performanceCategoryGroup"))
                ))
                .groupBy(loan.get("performanceCategoryGroup"));

        // Build where conditions dynamically
        List<Predicate> predicates = new ArrayList<>();
        if (initiatedByOrCreatedByMe != null) {
            predicates.add(cb.equal(loan.get("createdById"), initiatedByOrCreatedByMe));
        }
        if (sentToOrApprovedByMe != null) {
            predicates.add(cb.equal(loan.get("reviewedById"), sentToOrApprovedByMe));
        }

        if (branch != null) {
            predicates.add(cb.equal(loan.get("initiatorBranch"), branch));
        }
        if (isRequest != null) {
            predicates.add(cb.equal(loan.get("isLoanRequest"), isRequest));
        }
        if (isRecord != null) {
            predicates.add(cb.equal(loan.get("isLoanRecord"), isRecord));
        }

        // Filter by loanProductType
        if (loanProductType != null && !loanProductType.isEmpty()) {
            Predicate loanTypeNamePredicate;
            if (loanProductType.equals("Individual")) {
                loanTypeNamePredicate = cb.or(
                        cb.equal(loan.get("loanTypeName"), "Individual"),
                        cb.isNull(loan.get("loanTypeName"))
                );
            } else {
                loanTypeNamePredicate = cb.equal(loan.get("loanTypeName"), loanProductType);
            }
            predicates.add(loanTypeNamePredicate);
        }

        cq.where(cb.and(predicates.toArray(new Predicate[0])));
        cq.groupBy(loan.get("performanceCategoryGroup"));

        return entityManager.createQuery(cq).getResultList();
    }

}
