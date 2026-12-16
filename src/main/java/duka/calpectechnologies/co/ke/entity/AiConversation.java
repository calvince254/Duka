package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * A chat thread. SUPPORT threads belong to one signed-in tenant user;
 * PUBLIC threads belong to anonymous storefront visitors and are addressed
 * only by their unguessable publicId.
 */
@Entity
@Table(name = "ai_conversations", indexes = {
    @Index(name = "idx_ai_conv_public", columnList = "public_id"),
    @Index(name = "idx_ai_conv_support", columnList = "scope, tenant_id, user_id, status"),
    @Index(name = "idx_ai_conv_activity", columnList = "status, last_activity_at")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiConversation {

    public static final String SCOPE_SUPPORT = "SUPPORT";
    public static final String SCOPE_PUBLIC = "PUBLIC";
    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String CLOSE_USER = "USER";
    public static final String CLOSE_INACTIVITY = "INACTIVITY";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, length = 36)
    private String publicId;

    @Column(nullable = false, length = 20)
    private String scope;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = STATUS_OPEN;

    @Column(name = "close_reason", length = 20)
    private String closeReason;

    @Column(length = 160)
    private String title;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "last_activity_at", nullable = false)
    private LocalDateTime lastActivityAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (startedAt == null) {
            startedAt = now;
        }
        if (lastActivityAt == null) {
            lastActivityAt = now;
        }
    }
}
