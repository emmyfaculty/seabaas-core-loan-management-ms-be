package com.bazaratech.seabaas.model;

import java.io.Serializable;

import java.time.LocalDateTime;
import java.util.Collection;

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
@Table(name = "other_eligibility_req")
@Getter
@Setter
public class OtherEligibilityReqModel implements Serializable {
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Basic(optional = false)
    @Column(name = "title")
    private String title;
    @Column(name = "status")
    private String status;
    @Column(name = "description")
    private String description;
    @Column(name = "accepted_format")
    private String acceptedFormat;
    @Basic(optional = false)
    @Column(name = "is_doc_required")
    private boolean isDocRequired;
    @Basic(optional = false)
    @Column(name = "period_value")
    private int periodValue;
    @Column(name = "period")
    private String period;
    @Basic(optional = false)
    @Lob
    @Column(name = "created_by_id")
    private String createdById;
    @Basic(optional = false)
    @Column(name = "created_by")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;
    @Lob
    @Column(name = "last_modified_by_id")
    private String lastModifiedById;
    @Column(name = "last_modified_by")
    private String lastModifiedBy;
    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;
    @Column(name = "approved_by")
    private String approvedBy;
    @Lob
    @Column(name = "approved_by_id")
    private String approvedById;
    @Column(name = "approved_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime approvedDate;
    @Column(name = "tenant_id")
    private String tenantId;
    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;
    @Lob
    @Column(name = "deleted_by_id")
    private String deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
    @OneToMany(mappedBy = "otherEligibilityReqId")
    private Collection<EligibilityCriteriaSecurityDocModel> eligibilityCriteriaSecurityDocCollection;
}
