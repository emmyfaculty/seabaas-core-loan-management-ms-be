package co.peerless.seabaas.model.lms;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_repayment_details")
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class RepaymentDetailsModel {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_request_id", nullable = false, unique = true)
    private String requestId;

    @Column(name = "lm_repayment_account")
    private String repaymentAccount;

    @Column(name = "lm_amount_funded", nullable = false)
    private BigDecimal amountFunded;

    @Column(name = "lm_debit_account")
    private String debitAccount;

    @Column(name = "lm_loan_account", nullable = false)
    private String loanAccount;

    @Column(name = "lm_loan_id")
    private String loanId;

    @Column(name = "lm_schedule_id")
    private String scheduleId;

    @Column(name = "lm_status")
    private String status;

    @Column(name = "lm_created_date", nullable = false)
    private LocalDateTime createdDate;

    @Column(name = "lm_processed_date")
    private LocalDateTime processedDate;

    @PrePersist
    protected void onCreate() {
        createdDate = LocalDateTime.now();
    }
}
