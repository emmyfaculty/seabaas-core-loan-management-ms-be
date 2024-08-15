package com.bazaratech.seabaas.client.casa;
import java.math.BigDecimal;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CasaProductResponseDto {
    private String status;
    private String message;
    private CasaData data;


    @Getter
    @Setter
    public class CasaData {
        private UUID product_id;
        private UUID product_type_id;
        private String name;
        private String code;
        private String product_category;
        @JsonProperty("product_type_name")
        private String product_type_name;
    }
}


