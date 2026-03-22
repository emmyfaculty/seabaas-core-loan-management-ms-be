package co.peerless.seabaas.repository.lms.specification;

import co.peerless.seabaas.dto.request.BulkLiquidationSearchCriteria;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.sql.Timestamp;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class BulkLiquidationRequestSpecification {

    private BulkLiquidationRequestSpecification() {
    }

    public static Specification<LoanLiquidationRequestUploadModel> withSearchCriteria(BulkLiquidationSearchCriteria criteria) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (criteria.getId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("id"), criteria.getId()));
            }

            if (criteria.getBatchId() != null && !criteria.getBatchId().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("batchId"), criteria.getBatchId().trim()));
            }

            if (criteria.getStatus() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), criteria.getStatus()));
            }

            if (criteria.getStatuses() != null && !criteria.getStatuses().isEmpty()) {
                predicates.add(root.get("status").in(criteria.getStatuses()));
            }

            if (criteria.getCustomerId() != null && !criteria.getCustomerId().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("customerId"), criteria.getCustomerId().trim()));
            }

            if (criteria.getLoanAccount() != null && !criteria.getLoanAccount().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("loanAccount"), criteria.getLoanAccount().trim()));
            }

            if (criteria.getCustomerName() != null && !criteria.getCustomerName().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("customerName")),
                        "%" + criteria.getCustomerName().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getCustomerNumber() != null && !criteria.getCustomerNumber().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("customerNumber"), criteria.getCustomerNumber().trim()));
            }

            if (criteria.getProductName() != null && !criteria.getProductName().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("productName")),
                        "%" + criteria.getProductName().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getLoanType() != null && !criteria.getLoanType().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("loanType")),
                        criteria.getLoanType().toLowerCase().trim()
                ));
            }

            if (criteria.getLiquidationType() != null) {
                predicates.add(criteriaBuilder.equal(root.get("liquidationType"), criteria.getLiquidationType()));
            }

            if (criteria.getDateFrom() != null) {
                Timestamp startOfDay = Timestamp.valueOf(criteria.getDateFrom().atStartOfDay());
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("dateCreated"), startOfDay));
            }

            if (criteria.getDateTo() != null) {
                Timestamp endOfDay = Timestamp.valueOf(criteria.getDateTo().atTime(LocalTime.MAX));
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("dateCreated"), endOfDay));
            }

            if (criteria.getSearchTerm() != null && !criteria.getSearchTerm().trim().isEmpty()) {
                String searchPattern = "%" + criteria.getSearchTerm().toLowerCase().trim() + "%";
                Predicate loanAccountPredicate = criteriaBuilder.like(criteriaBuilder.lower(root.get("loanAccount")), searchPattern);
                Predicate customerNamePredicate = criteriaBuilder.like(criteriaBuilder.lower(root.get("customerName")), searchPattern);
                Predicate customerIdPredicate = criteriaBuilder.like(criteriaBuilder.lower(root.get("customerId")), searchPattern);
                Predicate customerNumberPredicate = criteriaBuilder.like(criteriaBuilder.lower(root.get("customerNumber")), searchPattern);
                Predicate batchIdPredicate = criteriaBuilder.like(criteriaBuilder.lower(root.get("batchId")), searchPattern);
                predicates.add(criteriaBuilder.or(
                        loanAccountPredicate,
                        customerNamePredicate,
                        customerIdPredicate,
                        customerNumberPredicate,
                        batchIdPredicate
                ));
            }

            if (criteria.getIsDeleted() != null) {
                predicates.add(criteriaBuilder.equal(root.get("isDeleted"), criteria.getIsDeleted()));
            }

            query.orderBy(criteriaBuilder.desc(root.get("dateCreated")));
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
