package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformRoleResponse {

    private Long id;
    private String name;
    private String description;
    private Boolean isSystemRole;
    private Set<String> permissions;
    private Long adminCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}