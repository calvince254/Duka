package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Password is required")
    private String password;

    /** Retry with true to end any session already signed in on another device. */
    @Builder.Default
    private Boolean forceLogin = false;

    /** Stable id for this browser or app install, used to recognise re-sign-ins from the same client. */
    private String clientId;

    /** Client-supplied label such as "Chrome on Windows" or "Calpex Duka app on android". */
    private String device;

    /** IANA timezone of the signing-in client, for an approximate location label. */
    private String timezone;
}
