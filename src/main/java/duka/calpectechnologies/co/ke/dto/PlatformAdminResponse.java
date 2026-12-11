package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformAdminResponse {

    private Long id;
    private String name;
    private String email;
    private List<Long> roleIds;
    private List<String> roleNames;
    private LocalDateTime createdAt;
}