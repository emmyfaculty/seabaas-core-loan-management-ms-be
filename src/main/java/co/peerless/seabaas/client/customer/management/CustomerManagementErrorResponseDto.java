package co.peerless.seabaas.client.customer.management;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CustomerManagementErrorResponseDto {
    
    @JsonProperty("status")
    private String status;
    
    @JsonProperty("error")
    private String error;
    
    @JsonProperty("errorCode")
    private String errorCode;
}

