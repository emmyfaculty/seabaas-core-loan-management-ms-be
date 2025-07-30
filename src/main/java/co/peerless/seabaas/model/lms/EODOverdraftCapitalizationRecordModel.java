package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.EODStatusEnum;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "lm_eod_overdraft_capitalization_record")
public class EODOverdraftCapitalizationRecordModel {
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

    @Column(name = "lm_capitalization_date")
    private LocalDate capitalizationDate;

    @Column(name = "lm_amount")
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_status")
    private EODStatusEnum status;

    @Column(name = "lm_message")
    private String description;

    
}
