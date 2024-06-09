package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import com.bazaratech.seabaas.enums.OverdraftTransactionTypeEnum;

@Entity
@Table(name = "overdraft_tranasaction")
@Getter
@Setter
public class OverdraftTransactionModel {
    private static final long serialVersionUID = 1L;
    
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "overdraft_session_id")
    private UUID overdraftSessionId;

    @Column(name = "value")
    private Double value;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type") 
    private OverdraftTransactionTypeEnum transactionType;

    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;


}
