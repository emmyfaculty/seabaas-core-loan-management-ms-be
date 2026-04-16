package co.peerless.seabaas.repository.lms.specification;

import co.peerless.seabaas.dto.request.BulkLoanSearchCriteria;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.sql.Timestamp;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class BulkLoanRequestSpecification {

    private BulkLoanRequestSpecification() {
        // Private constructor to prevent instantiation
    }

    public static Specification<BulkLoanRequestModel> withSearchCriteria(BulkLoanSearchCriteria criteria) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (criteria.getBatchId() != null && !criteria.getBatchId().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("batchId"), criteria.getBatchId().trim()));
            }

            if (criteria.getValidationStatus() != null && !criteria.getValidationStatus().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("validationStatus"), criteria.getValidationStatus().trim()));
            }

            List<String> requestStatuses = mergeLoanStatusFilters(criteria);
            if (!requestStatuses.isEmpty()) {
                predicates.add(root.get("status").in(requestStatuses));
            }

            if (criteria.getCustomerId() != null && !criteria.getCustomerId().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("customerId"), criteria.getCustomerId().trim()));
            }

            if (criteria.getAccountNumber() != null && !criteria.getAccountNumber().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("acctNo"), criteria.getAccountNumber().trim()));
            }

            if (criteria.getProductName() != null && !criteria.getProductName().trim().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("productName")),
                        "%" + criteria.getProductName().toLowerCase().trim() + "%"
                ));
            }

            if (criteria.getLoanTypeName() != null && !criteria.getLoanTypeName().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("loanTypeName"), criteria.getLoanTypeName().trim()));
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
                Predicate customerNamePredicate = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("customerName")), searchPattern);
                Predicate acctNoPredicate = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("acctNo")), searchPattern);
                Predicate customerIdPredicate = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("customerId")), searchPattern);
                Predicate batchIdPredicate = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("batchId")), searchPattern);
                predicates.add(criteriaBuilder.or(customerNamePredicate, acctNoPredicate, customerIdPredicate, batchIdPredicate));
            }

            if (criteria.getIsDeleted() != null) {
                predicates.add(criteriaBuilder.equal(root.get("isDeleted"), criteria.getIsDeleted()));
            }

            // Order by dateCreated desc
            query.orderBy(criteriaBuilder.asc(root.get("dateCreated")));

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    /** Merges {@code status} and {@code statuses} into one {@code IN} on per-request LoanStatus values. */
    private static List<String> mergeLoanStatusFilters(BulkLoanSearchCriteria criteria) {
        List<String> raw = new ArrayList<>();
        if (criteria.getStatuses() != null) {
            for (String s : criteria.getStatuses()) {
                if (s != null && !s.trim().isEmpty()) {
                    raw.add(s.trim().toUpperCase());
                }
            }
        }
        if (criteria.getStatus() != null && !criteria.getStatus().trim().isEmpty()) {
            raw.add(criteria.getStatus().trim().toUpperCase());
        }
        if (raw.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(new LinkedHashSet<>(raw));
    }
}
