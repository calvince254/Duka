package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.Role;
import duka.calpectechnologies.co.ke.entity.User;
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
public class TenantUserResponse {

    private Long id;
    private Long tenantId;
    private String name;
    private String email;
    private Boolean active;
    private Boolean canSell;
    private Boolean mustChangePassword;
    private Boolean owner;
    private List<RoleSummary> roles;
    private LocalDateTime createdAt;

    public record RoleSummary(Long id, String name) {}

    public static TenantUserResponse from(User user, List<Role> roles) {
        return TenantUserResponse.builder()
                .id(user.getId())
                .tenantId(user.getTenantId())
                .name(user.getName())
                .email(user.getEmail())
                .active(user.getActive())
                .canSell(user.getCanSell())
                .mustChangePassword(user.getMustChangePassword())
                .owner(roles.stream().anyMatch(role ->
                        Boolean.TRUE.equals(role.getIsSystemRole()) && "OWNER".equals(role.getName())))
                .roles(roles.stream().map(role -> new RoleSummary(role.getId(), role.getName())).toList())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
