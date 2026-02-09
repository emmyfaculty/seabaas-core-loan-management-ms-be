package co.peerless.seabaas.client.user;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserProfileDto {
    private UUID id;
    @Setter(AccessLevel.NONE)
    private String username;
    @Setter(AccessLevel.NONE)
    private String email;
    private String firstname;
    private String lastname;
    private String image;
    private String phone;
    private String external_reference;
    private int failed_password_attempts;
    private String last_password_change_date;
    private Boolean is_staff;
    private Boolean is_active;
    private Boolean is_superuser;
    private String prev_last_login;
    private String last_login;
    private String created_at;
    private String updated_at;
    private Boolean verified;
    private Boolean is_admin;
    private Boolean is_locked;
    private Boolean force_change_password;
    private List<String> branch_code;
    private String branch;
    private String team;
    private String status;
    private String deactivation_reason;
    private String group_id;
    private String username_format;
    private String dao_code;
    private String department;
    private String tenant;
    private String initiator;
    private String approved_by;
    private List<String> groups;
    private List<String> user_permissions;
    private List<String> roles;
    @JsonProperty(value = "session_id")
    private String sessionId;
    private String tenant_id;
    private List<String> permissions;
    private String customer_id;
    private Boolean is_relationship_manager;
    private String gender;
    private String gender_custom;
    private String gender_display;

    // if username is null or "" the use email as username
    public void setUsername(String username) {
        this.username = (username == null || username == "") ? this.email : username;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}

