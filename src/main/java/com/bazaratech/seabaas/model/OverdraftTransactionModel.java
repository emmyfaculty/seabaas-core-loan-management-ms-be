package com.bazaratech.seabaas.model;

import com.bazaratech.seabaas.enums.OverdraftTransactionTypeEnum;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.sql.Timestamp;
import java.util.UUID;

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
