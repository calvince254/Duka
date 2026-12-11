package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.Size;

public record ReceiptFooterRequest(
        @Size(max = 500, message = "Receipt footer must be at most 500 characters")
        String receiptFooter
) {}
