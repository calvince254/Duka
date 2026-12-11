package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class TenantPackageUpdateRequest {

    @NotNull(message = "Package is required")
    private Long packageId;

    private LocalDate endDate;
}
