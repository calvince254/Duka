package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "platform_settings")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformSetting {

    @Id
    private Long id;

    @Column(name = "platform_name", length = 120)
    @Builder.Default
    private String platformName = "Calpex Duka";

    @Column(name = "support_email", length = 200)
    private String supportEmail;

    @Column(name = "support_phone", length = 50)
    private String supportPhone;

    @Lob
    @Column(name = "payment_instructions", columnDefinition = "TEXT")
    private String paymentInstructions;

    @Column(name = "allow_self_registration", nullable = false)
    @Builder.Default
    private boolean allowSelfRegistration = true;

    /** Extra shop types the platform admin added on top of the built-in catalog (JSON array). */
    @Lob
    @Column(name = "custom_business_types", columnDefinition = "TEXT")
    private String customBusinessTypes;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
