package com.bazaratech.seabaas.model.lms;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Table(name = "lm_customer_group_obligor_limit")
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerGroupObligorLimitModel {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @NotNull
    @Column(name = "lm_customer_group_id")
    private String customerGroupId;

    @NotNull
    @Column(name = "lm_obligor_limit")
    private BigDecimal obligorLimit;

    @Column(name = "lm_justification")
    private String justification;

}
