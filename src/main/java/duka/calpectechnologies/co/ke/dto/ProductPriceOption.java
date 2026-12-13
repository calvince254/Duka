package duka.calpectechnologies.co.ke.dto;

import java.math.BigDecimal;

/** One selling price the product currently has stock at, with its on-hand units. */
public record ProductPriceOption(BigDecimal price, int quantity) {
}
