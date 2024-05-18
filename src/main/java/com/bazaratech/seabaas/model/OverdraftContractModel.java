package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

@Entity
@Table(name = "over_draft_contract")
@Getter
@Setter
public class OverdraftContractModel {
    private static final long serialVersionUID = 1L;
    
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "custtomer_id")
    private UUID customerId;

}
