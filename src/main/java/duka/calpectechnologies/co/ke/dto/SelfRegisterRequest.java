package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SelfRegisterRequest(
        @NotBlank(message = "Business name is required")
        @Size(min = 2, max = 150) String businessName,
        @NotBlank(message = "Your name is required")
        @Size(min = 2, max = 100) String ownerName,
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address") String email,
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be at least 8 characters")
        String password
) {}
