package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrintSheetRequest {

    @NotEmpty(message = "At least one product ID is required")
    private List<Long> productIds;

    @Builder.Default
    private Boolean includeLabel = true;
}
