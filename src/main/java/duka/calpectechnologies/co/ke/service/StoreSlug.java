package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.entity.Tenant;

import java.text.Normalizer;
import java.util.Locale;

public final class StoreSlug {

    private StoreSlug() {
    }

    /**
     * Stable public store identifier derived from the business name, e.g.
     * "TechHub Nairobi" -> "techhub-nairobi". Tenants created before subdomains
     * existed fall back to a name-derived slug.
     */
    public static String forTenant(Tenant tenant) {
        if (tenant == null) {
            return null;
        }
        if (tenant.getSubdomain() != null && !tenant.getSubdomain().isBlank()) {
            return tenant.getSubdomain().trim().toLowerCase(Locale.ROOT);
        }
        String slug = slugify(tenant.getName());
        return slug.isEmpty() ? "store-" + tenant.getId() : slug;
    }

    public static String slugify(String value) {
        if (value == null) {
            return "";
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return normalized.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
