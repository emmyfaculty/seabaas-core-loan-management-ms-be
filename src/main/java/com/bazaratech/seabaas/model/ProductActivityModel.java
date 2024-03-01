package com.bazaratech.seabaas.model;

import java.io.Serializable;

import java.time.LocalDateTime;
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
@Table(name = "product_activity")
@Getter
@Setter
public class ProductActivityModel implements Serializable {

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Column(name = "comment")
    private String comment;
    @Column(name = "action")
    private String action;
    @Basic(optional = false)
    @Lob
    @Column(name = "created_by_id")
    private String createdById;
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
    @JoinColumn(name = "product_id", referencedColumnName = "id")
    @ManyToOne
    private ProductModel productId;
}
