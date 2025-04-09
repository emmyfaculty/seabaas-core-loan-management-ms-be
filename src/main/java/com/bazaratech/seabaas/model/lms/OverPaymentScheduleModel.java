package com.bazaratech.seabaas.model.lms;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_over_payment_schedule")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OverPaymentScheduleModel {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_schedule_id", nullable = false)
    private UUID scheduleId;

    @Column(name = "lm_loan_id", nullable = false)
    private UUID loanId;

    @Column(name = "lm_total_amount", nullable = false)
    private BigDecimal totalAmount;

    @Column(name = "lm_total_amount_paid", nullable = false)
    private BigDecimal totalAmountPaid;

    @Column(name = "lm_created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
