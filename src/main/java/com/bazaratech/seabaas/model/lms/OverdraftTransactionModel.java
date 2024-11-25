package com.bazaratech.seabaas.model.lms;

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

import org.checkerframework.checker.units.qual.C;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

@Entity
@Table(name = "lm_overdraft_transaction")
@Getter
@Setter
public class OverdraftTransactionModel {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_overdraft_session_id")
    private UUID overdraftSessionId;

    @Column(name = "lm_overdraft_contract_id")
    private UUID overdraftContractId;

    @Column(name = "lm_value")
    private BigDecimal value;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_transaction_type")
    private OverdraftTransactionTypeEnum transactionType;

    @Column(name = "lm_principal_balance")
    private BigDecimal principalBalance;

    @Column(name = "lm_transaction_id", nullable = true)
    private String transactionId;

    @Column(name = "lm_narration")
    private String narration;

    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;
}

