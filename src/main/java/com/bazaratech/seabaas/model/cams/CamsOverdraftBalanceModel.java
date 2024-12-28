package com.bazaratech.seabaas.model.cams;

import java.math.BigDecimal;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.NamedStoredProcedureQuery;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.StoredProcedureParameter;
import lombok.Getter;
import lombok.Setter;


@Setter
@Getter
@Entity
@NamedStoredProcedureQuery(name = "CamsOverdraftBalanceModel.getCamsOverdraftBalance", procedureName = "sumofoverdraftamountused", parameters = {
    @StoredProcedureParameter(mode = ParameterMode.IN, name = "accountnumber", type = String.class),
    @StoredProcedureParameter(mode = ParameterMode.OUT, name = "totalamount", type = BigDecimal.class)
})

@JsonIgnoreProperties(ignoreUnknown = true)
public class CamsOverdraftBalanceModel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    
    @Column(name = "totalamount")
    private BigDecimal totalAmount; 
}
