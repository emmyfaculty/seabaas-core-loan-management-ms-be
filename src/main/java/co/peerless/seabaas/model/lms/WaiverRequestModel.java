package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.WaiverRequestStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_waiver_request")
@Setter
@Getter
public class WaiverRequestModel {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;
    @NotNull
    @Column(name = "lm_loan_id")
    private UUID loanId;

    @NotNull
    @Column(name = "lm_request_id")
    private UUID requestId;

    @Column(name = "lm_new_principal")
    private BigDecimal newPrincipal;

    @Column(name = "lm_new_tenor")
    private Integer newTenor;

    @Column(name = "lm_new_interest_rate")
    private BigDecimal newInterestRate;

    @Column(name = "lm_reason")
    private String reason;

    @Column(name = "lm_supporting_document")
    private String supportingDocument;

    @Column(name = "lm_status")
    @Enumerated(EnumType.STRING)
    private WaiverRequestStatus status;

    @Column(name = "lm_created_at")
    private LocalDateTime createdAt;

    @Column(name = "lm_created_by")
    private String createdBy;

    @Column(name = "lm_created_by_id")
    @NotNull
    private UUID createdById;

    @Column(name = "lm_updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "lm_updated_by")
    private String updatedBy;

    @Column(name = "lm_updated_by_id")
    private UUID updatedById;

    @Column(name = "lm_request_type")
    @Enumerated(EnumType.STRING)
    private LoanRequestType requestType;
}
