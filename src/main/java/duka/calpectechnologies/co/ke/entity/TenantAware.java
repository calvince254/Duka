package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Filter;

@MappedSuperclass
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
@Getter
@Setter
public abstract class TenantAware {

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
}
