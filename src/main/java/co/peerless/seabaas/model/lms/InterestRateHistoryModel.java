package co.peerless.seabaas.model.lms;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
