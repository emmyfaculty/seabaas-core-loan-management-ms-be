package com.bazaratech.seabaas.model;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Basic;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "system_events_audit")
@Getter
@Setter
public class SystemEventsAuditModel {
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "event_type")
    private LoanActivityState eventType;

    @Column(name = "event_description")
    private String eventDescription;
    @Basic(optional = false)

    @Column(name = "actor_id")
    private UUID actorId;
    @Column(name = "actor_username")
    private String actorUsername;

    @Column(name = "details")
    private String details;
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
    private Timestamp dateCreated;
    @Column(name = "last_modified_by_id")
    private UUID lastModifiedById;
    @Column(name = "last_modified_by")
    private String lastModifiedBy;
    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;

    /*
    @ManyToOne(fetch = FetchType.EAGER,cascade= CascadeType.MERGE, optional = false)
    @JoinColumn(name = "loan_id", referencedColumnName = "id")

     */
    @Column(name = "loan_id")
    private UUID loanId;
    @Column(name= "user_agent")
    private String userAgent;

}
