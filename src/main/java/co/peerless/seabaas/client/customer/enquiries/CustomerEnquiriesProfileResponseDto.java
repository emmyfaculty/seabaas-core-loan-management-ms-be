package co.peerless.seabaas.client.customer.enquiries;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CustomerEnquiriesProfileResponseDto {

    private String status;
    private String message;
    private CustomerProfileDto data;
    private Integer responseCode;

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CustomerProfileDto {
        private String customerId;
        private String customerType;
        private String status;
        private Boolean monitoring;
        private Boolean isTerminated;
        private String approvalStatus;
        private String tenantId;
        private String initiator;
        private String initiatorId;
        private String approver;
        private String approverId;
        private String branch;
        private String approverBranch;
        private String department;
        private Boolean requiresRegularization;
        private Boolean isAutoReactivationOnly;
        private String categoryOfCustomer;
        private String categoryOfBusiness;
        private String relatedEntity;
        private String customerSubType;
        private String createdAt;
        private String updatedAt;
        @JsonProperty("customer_profiles")
        private List<CustomerProfileDetailDto> customer_profiles;
    }

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CustomerProfileDetailDto {
        private String customerProfileId;
        private String customerId;
        private String title;
        private String firstName;
        private String surname;
        private String otherNames;
        private String customerNumber;
        private String mobileNumber;
        private String alternateMobileNumber;
        private String emailAddress;
        private String dateOfBirth;
        private String companyNameBusiness;
        private String bvn;
        private String nin;
        private String certificateOfIncorporation;
        private String taxIdentificationNumber;
        private String nationality;
        private String categoryOfBusiness;
        private String dateOfRegistration;
        private String introducer;
        private String searchText;
        private String sectorId;
        private String industryId;
        private String targetId;
        @JsonProperty("customerProfileData")
        private CustomerProfileDataDto customerProfileData;
    }

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CustomerProfileDataDto {
        private String branch;
        private String bvn;
        private String customerEntityId;
        private String customerStatus;
        private String dateOfBirth;
        private String email;
        private String emailAddress;
        private String firstName;
        private String gender;
        private String mobileNumber;
        private String nationality;
        private String otherNames;
        private String residence;
        private String sms;
        private String state;
        private String street;
        private String surname;
        private Integer target;
        private String title;
    }
}

