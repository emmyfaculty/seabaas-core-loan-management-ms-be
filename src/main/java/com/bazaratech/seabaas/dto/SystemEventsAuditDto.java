package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.model.LoanModel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "SystemEventsAudit")
@Getter
@Setter
public class SystemEventsAuditDto implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "id")
    private UUID id;
    @Basic(optional = false)
    @Column(name = "event_type")
    private String eventType;
    @Lob
    @Column(name = "event_description")
    private UUID eventDescription;
    @Basic(optional = false)
    @Lob
    @Column(name = "actor_id")
    private UUID actorId;
    @Column(name = "actor_username")
    private String actorUsername;
    @Lob
    @Column(name = "details")
    private UUID details;
    @Column(name = "access_ip_address")
    private String accessIpAddress;
    @Column(name = "access_location")
    private String accessLocation;
    @Basic(optional = false)
    @Column(name = "created_by")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;
    @Lob
    @Column(name = "last_modified_by_id")
    private UUID lastModifiedById;
    @Column(name = "last_modified_by")
    private String lastModifiedBy;
    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private LoanModel loanId;

}
