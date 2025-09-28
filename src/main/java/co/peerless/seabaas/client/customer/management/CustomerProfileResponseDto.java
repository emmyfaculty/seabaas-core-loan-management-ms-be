package co.peerless.seabaas.client.customer.management;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CustomerProfileResponseDto {

    @JsonProperty("data")
    private CustomerProfileDto customerProfile;
    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CustomerProfileDto {
        private String customerId;
        private String customerType;
        private String status;
        private String approvalStatus;
        private String approver;
        private String categoryOfCustomer;
        private String approverId;
        private String branch;
        private Boolean monitoring;
        private Boolean isTerminated;
        private String tenantId;
        private String initiator;
        private String initiatorId;
        @JsonProperty("customer_profiles")
        public List<ProfileDto> customer_profiles;
        public List<CustomerProductDto> customer_products;
        private String categoryOfCustomer;
    }
}

