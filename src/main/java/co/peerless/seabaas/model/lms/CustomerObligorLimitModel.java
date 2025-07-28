package co.peerless.seabaas.model.lms;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Table(name = "lm_customer_obligor_limit")
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerObligorLimitModel {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;
    
    @NotNull
    @Column(name = "lm_customer_id")
    private String customerId;

    @Column(name = "lm_customer_category_id")
    private String customerCategoryId;

    @NotNull
    @Column(name = "lm_obligor_limit")
    private BigDecimal obligorLimit;

    @Column(name = "lm_justification")
    private String justification;

}
