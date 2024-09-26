package com.bazaratech.seabaas.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "lm_eod_repayment_record")
public class EODRepaymentRecordModel {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_repayment_date")
    private LocalDateTime repaymentDate;

    @Column(name = "lm_repayment_schedule_id")
    private UUID repaymentScheduleId;

    @Column(name = "lm_amount")
    private BigDecimal amount;

    @Column(name = "lm_status")
    private String status;

    @Column(name = "lm_message")
    private String description;

    
}
