package co.peerless.seabaas.client.customer.enquiries;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CustomerEnquiriesProductDto {

    private String accountNumber;
}
