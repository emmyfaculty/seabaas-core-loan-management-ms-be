package co.peerless.seabaas.client.auth;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TokenValidatorResponse {
    private String detail;
    private String code;
}
