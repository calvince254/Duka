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
public class PlatformAdminRolesRequest {

    @NotEmpty(message = "At least one role must be assigned")
    private List<Long> roleIds;
}