package com.bazaratech.seabaas.model;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "eligibilitycriteriasecuritydoc", catalog = "seaDev", schema = "seadev")
@Getter
@Setter
public class EligibilityCriteriaSecurityDocModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private String id;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Column(name = "Value")
    private BigDecimal value;
    @Column(name = "Unit")
    private String unit;
    @Column(name = "SecurityDocName")
    private String securityDocName;
    @Lob
    @Column(name = "OtherEligibilityReqJson")
    private String otherEligibilityReqJson;
    @Lob
    @Column(name = "ProductId")
    private String productId;
    @Column(name = "Type")
    private String type;
    @JoinColumn(name = "OtherEligibilityReqId", referencedColumnName = "Id")
    @ManyToOne
    private OtherEligibilityReqModel otherEligibilityReqId;
    @JoinColumn(name = "ProductEligibilityCriteriaId", referencedColumnName = "Id")
    @ManyToOne(optional = false)
    private ProductEligibilityCriteriaModel productEligibilityCriteriaId;
    @JoinColumn(name = "SecurityDocId", referencedColumnName = "Id")
    @ManyToOne
    private SecurityDocumentModel securityDocId;
}
