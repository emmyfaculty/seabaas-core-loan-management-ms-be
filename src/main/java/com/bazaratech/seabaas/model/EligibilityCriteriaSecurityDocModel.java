package com.bazaratech.seabaas.model;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "eligibility_criteria_security_doc")
@Getter
@Setter
public class EligibilityCriteriaSecurityDocModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Column(name = "value")
    private BigDecimal value;
    @Column(name = "unit")
    private String unit;
    @Column(name = "security_doc_name")
    private String securityDocName;
    @Lob
    @Column(name = "other_eligibility_req_json")
    private String otherEligibilityReqJson;
    @Lob
    @Column(name = "product_id")
    private String productId;
    @Column(name = "type")
    private String type;
    @JoinColumn(name = "other_eligibility_req_id", referencedColumnName = "id")
    @ManyToOne
    private OtherEligibilityReqModel otherEligibilityReqId;
    @JoinColumn(name = "product_eligibility_criteria_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private ProductEligibilityCriteriaModel productEligibilityCriteriaId;
    @JoinColumn(name = "security_doc_id", referencedColumnName = "id")
    @ManyToOne
    private SecurityDocumentModel securityDocId;
}
