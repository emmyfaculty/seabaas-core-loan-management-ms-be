package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "loan_repayment_schedule")
@Getter
@Setter
public class LoanRepaymentScheduleModel implements Serializable {
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Basic(optional = false)
    @Lob
    @Column(name = "schedule_data")
    private String scheduleData;
    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;
    @Lob
    @Column(name = "deleted_by_id")
    private String deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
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
    @Basic(optional = false)
    @Column(name = "tenant_id")
    private String tenantId;

    @JsonBackReference
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne
    private LoanModel loanId;

}
