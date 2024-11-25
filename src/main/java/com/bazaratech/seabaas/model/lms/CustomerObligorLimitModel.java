package com.bazaratech.seabaas.model.lms;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import java.math.BigDecimal;

import org.hibernate.annotations.GenericGenerator;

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
