package co.peerless.seabaas.client.customer.management;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProfileDto {

    private String sms;
    private String email;
    private String emailAddress;
    private String mailingAddress;
    private String firstName;
    private String mobileNumber;
    private String branch;
    private String surname;
    private String otherNames;
    private String companyNameBusiness;
    private String bvn;
}
