package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "platform_admin_roles", indexes = {
    @Index(name = "idx_platform_admin_roles_admin", columnList = "platform_admin_id"),
    @Index(name = "idx_platform_admin_roles_role", columnList = "platform_role_id")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uk_platform_admin_role", columnNames = {"platform_admin_id", "platform_role_id"})
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformAdminRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "platform_admin_id", nullable = false)
    private Long platformAdminId;

    @Column(name = "platform_role_id", nullable = false)
    private Long platformRoleId;

    @Column(name = "assigned_by")
    private Long assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private LocalDateTime assignedAt;

    @PrePersist
    protected void onAssign() {
        assignedAt = LocalDateTime.now();
    }
}