package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class StoreInquiryCreateRequest {

    @NotBlank(message = "Please enter your name")
    @Size(max = 120, message = "Name is too long")
    private String customerName;

    @NotBlank(message = "Please enter your email")
    @Email(message = "Enter a valid email address")
    @Size(max = 160, message = "Email is too long")
    private String customerEmail;

    @NotBlank(message = "Please enter your phone number")
    @Pattern(regexp = "^[+0-9][0-9 ()-]{6,19}$", message = "Enter a valid phone number")
    private String customerPhone;

    @Size(max = 2000, message = "Instructions are too long")
    private String instructions;

    @NotEmpty(message = "Add at least one item before sending an inquiry")
    @Valid
    private List<Item> items;

    @Data
    public static class Item {

        @NotNull(message = "Product is required")
        private Long productId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 999, message = "Quantity is too large")
        private Integer quantity;
    }
}
