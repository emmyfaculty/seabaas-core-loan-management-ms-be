package com.bazaratech.seabaas.model.lms;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_loan_interest_rate_history")
@Getter
@Setter
@NoArgsConstructor
public class InterestRateHistoryModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "lm_id")
    private Long id;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_old_rate")
    private BigDecimal oldRate;

    @Column(name = "lm_new_rate")
    private BigDecimal newRate;

    @Column(name = "lm_initiated_by")
    private String initiatedBy;

    @Column(name = "lm_created_time")
    private LocalDateTime createdTime;
}
