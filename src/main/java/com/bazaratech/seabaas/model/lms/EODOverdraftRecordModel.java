package com.bazaratech.seabaas.model.lms;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.util.converters.EODStatusConverter;
import jakarta.persistence.*;
import org.hibernate.annotations.GenericGenerator;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "lm_eod_overdraft_record")
public class EODOverdraftRecordModel {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_overdraft_contract_id")
    private UUID overdraftContractId;

    @Column(name = "lm_accrual_date")
    private LocalDate accrualDate;

    @Column(name = "lm_amount")
    private BigDecimal amount;

    @Convert(converter = EODStatusConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_status")
    private EODStatusEnum status;

    @Column(name = "lm_message")
    private String description;

    
}
