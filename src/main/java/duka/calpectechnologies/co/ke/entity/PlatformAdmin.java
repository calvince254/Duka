package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "platform_admins")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformAdmin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "current_session_id", length = 64)
    private String currentSessionId;

    @Column(name = "current_session_client_id", length = 64)
    private String currentSessionClientId;

    @Column(name = "current_session_device", length = 120)
    private String currentSessionDevice;

    @Column(name = "current_session_location", length = 120)
    private String currentSessionLocation;

    @Column(name = "current_session_started_at")
    private LocalDateTime currentSessionStartedAt;

    @Column(name = "current_session_last_seen_at")
    private LocalDateTime currentSessionLastSeenAt;

    @Column(name = "reset_token", length = 64)
    private String resetToken;

    @Column(name = "reset_token_expires_at")
    private LocalDateTime resetTokenExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
