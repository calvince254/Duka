package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PaymentRequestCreateRequest {

    @NotNull(message = "Package is required")
    private Long packageId;

    @Size(max = 300, message = "Note must be at most 300 characters")
    private String note;
}
