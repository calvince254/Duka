package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * One AI provider/model configuration. Only one row may be active at a time;
 * that model is used across the whole system.
 */
@Entity
@Table(name = "ai_configs", indexes = {
    @Index(name = "idx_ai_config_active", columnList = "active")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    // OPENAI, OPENAI_COMPATIBLE, GEMINI, ANTHROPIC
    @Column(nullable = false, length = 40)
    private String provider;

    @Column(name = "base_url", length = 300)
    private String baseUrl;

    @Column(nullable = false, length = 120)
    private String model;

    @Column(name = "api_key_encrypted", nullable = false, columnDefinition = "TEXT")
    private String apiKeyEncrypted;

    @Column(name = "api_key_hint", length = 20)
    private String apiKeyHint;

    // Optional JSON object merged into the provider request body (e.g. temperature).
    @Column(name = "extra_json", columnDefinition = "TEXT")
    private String extraJson;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = false;

    @Column(name = "last_test_status", length = 20)
    private String lastTestStatus;

    @Column(name = "last_test_message", length = 500)
    private String lastTestMessage;

    @Column(name = "last_test_at")
    private LocalDateTime lastTestAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
