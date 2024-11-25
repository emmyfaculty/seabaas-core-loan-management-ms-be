package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.lms.LoanModel;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

public class LoanSpecifications {

    public static Specification<LoanModel> findByApplicationStageAndCreatedByIdAndRequestStatusAndIsLoanRequest(
            LoanActivityState applicationStage, UUID createdById, RequestStatusEnum requestStatus, boolean isLoanRecord) {
        return (root, query, cb) -> {
            Predicate predicate = cb.conjunction();
            if (applicationStage != null) {
                predicate = cb.and(predicate, cb.equal(root.get("applicationStage"), applicationStage));
            }
            if (createdById != null) {
                predicate = cb.and(predicate, cb.equal(root.get("createdById"), createdById));
            }
            if (requestStatus != null) {
                predicate = cb.and(predicate, cb.equal(root.get("requestStatus"), requestStatus));
            }
            predicate = cb.and(predicate, cb.equal(root.get("isLoanRecord"), isLoanRecord));
            return predicate;
        };
    }
}
