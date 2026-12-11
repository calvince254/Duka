package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QrLabelSheetRequest {

    @NotEmpty(message = "Add at least one item to the QR cart")
    @Valid
    private List<Item> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {

        @NotNull(message = "Product is required")
        private Long productId;

        @NotNull(message = "Label count is required")
        @Min(value = 1, message = "At least 1 label per item")
        @Max(value = 1000, message = "At most 1000 labels per item")
        private Integer count;
    }
}
