package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record CartReservationRequest(
        @NotBlank(message = "Cart reference is required") String cartRef,
        @Valid List<Item> items
) {
    public record Item(
            @NotNull(message = "Product ID is required") Long productId,
            @NotNull(message = "Quantity is required")
            @Min(value = 1, message = "Quantity must be at least 1") Integer quantity,
            // Selling price of the cart line; defaults to the product's current price.
            BigDecimal unitPrice
    ) {}
}
