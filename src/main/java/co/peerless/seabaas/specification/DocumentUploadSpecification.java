package co.peerless.seabaas.specification;

import co.peerless.seabaas.dto.request.DocumentSearchRequest;
import co.peerless.seabaas.model.lms.DocumentUploadModel;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * JPA Specification for building dynamic queries for DocumentUploadModel based on search criteria.
 */
public class DocumentUploadSpecification {

    /**
     * Creates a specification based on the provided search criteria.
     * Only non-null criteria are included in the query.
     *
     * @param searchRequest The search criteria
     * @return A Specification that can be used with JpaSpecificationExecutor
     */
    public static Specification<DocumentUploadModel> getSearchSpecification(DocumentSearchRequest searchRequest) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Exact match filters
            if (searchRequest.getDocumentId() != null && !searchRequest.getDocumentId().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("documentId"), searchRequest.getDocumentId()));
            }

            if (searchRequest.getDocumentType() != null && !searchRequest.getDocumentType().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("documentType"), searchRequest.getDocumentType()));
            }

            if (searchRequest.getUploadType() != null && !searchRequest.getUploadType().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("uploadType"), searchRequest.getUploadType()));
            }
            if (searchRequest.getFileName() != null && !searchRequest.getFileName().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("fileName")),
                        "%" + searchRequest.getFileName().toLowerCase() + "%"
                ));
            }
            if (searchRequest.getOriginalFilename() != null && !searchRequest.getOriginalFilename().isEmpty()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("originalFilename")),
                        "%" + searchRequest.getOriginalFilename().toLowerCase() + "%"
                ));
            }
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
