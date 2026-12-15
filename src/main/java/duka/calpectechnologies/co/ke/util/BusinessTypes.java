package duka.calpectechnologies.co.ke.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import duka.calpectechnologies.co.ke.exception.BadRequestException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The platform-wide catalog of shop types. The platform admin may add extra
 * types on top of the built-in list; tenants pick up to five from the
 * effective catalog only. Stored names are the single source of truth for
 * spelling, so the public directory filters shops by these names.
 */
public final class BusinessTypes {

    public static final int MAX_PER_TENANT = 5;
    public static final int MAX_PLATFORM_EXTRA = 100;
    public static final int MAX_NAME_LENGTH = 40;

    public static final List<String> CATALOG = List.of(
            "Electronics",
            "Mobile Phones & Accessories",
            "Groceries",
            "Cereals & Grains",
            "Fresh Produce",
            "Butchery",
            "Fish & Seafood",
            "Bakery",
            "Beverages & Drinks",
            "Dairy",
            "Fashion & Clothing",
            "Shoes & Bags",
            "Cosmetics & Beauty",
            "Pharmacy & Health",
            "Baby & Kids",
            "Furniture",
            "Hardware & Building",
            "Home & Kitchen",
            "Stationery & Books",
            "Agro-vet & Farm Supplies",
            "Pets",
            "Sports & Outdoors",
            "Jewellery & Watches",
            "Auto & Spares",
            "Wholesale & Distribution",
            "General Shop",
            "Services"
    );

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private BusinessTypes() {
    }

    public static List<String> read(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> types = MAPPER.readValue(json, new TypeReference<List<String>>() { });
            return types == null ? List.of() : canonicalAll(types);
        } catch (Exception invalid) {
            return List.of();
        }
    }

    public static String write(List<String> types) {
        try {
            return MAPPER.writeValueAsString(types == null ? List.of() : canonicalAll(types));
        } catch (Exception impossible) {
            throw new BadRequestException("Shop types could not be saved. Try again.");
        }
    }

    /**
     * Trims, de-duplicates and validates types a tenant picked. Names must
     * match the effective catalog (built-ins plus platform extras) and are
     * stored in their canonical spelling.
     */
    public static List<String> cleanAgainst(List<String> requested, List<String> allowed) {
        if (requested == null) {
            return List.of();
        }
        List<String> picked = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : requested) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String name = collapse(raw);
            String canonical = allowed.stream()
                    .filter(type -> type.equalsIgnoreCase(name))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException(
                            "\u201c" + name + "\u201d is not a shop type on this platform. "
                                    + "Pick one from the list."));
            if (seen.add(canonical.toLowerCase())) {
                picked.add(canonical);
            }
        }
        if (picked.size() > MAX_PER_TENANT) {
            throw new BadRequestException("Choose at most " + MAX_PER_TENANT + " shop types.");
        }
        return List.copyOf(picked);
    }

    /** Validates the extra types a platform admin adds; built-ins cannot be repeated. */
    public static List<String> cleanPlatformExtra(List<String> requested) {
        if (requested == null) {
            return List.of();
        }
        List<String> extras = new ArrayList<>();
        for (String raw : requested) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String name = collapse(raw);
            if (name.length() > MAX_NAME_LENGTH) {
                throw new BadRequestException(
                        "Shop type names must be at most " + MAX_NAME_LENGTH + " characters.");
            }
            if (CATALOG.stream().anyMatch(type -> type.equalsIgnoreCase(name))) {
                throw new BadRequestException(
                        "\u201c" + name + "\u201d is already a built-in shop type.");
            }
            if (extras.stream().anyMatch(type -> type.equalsIgnoreCase(name))) {
                continue;
            }
            extras.add(name);
        }
        if (extras.size() > MAX_PLATFORM_EXTRA) {
            throw new BadRequestException(
                    "Add at most " + MAX_PLATFORM_EXTRA + " extra shop types.");
        }
        return List.copyOf(extras);
    }

    private static String collapse(String value) {
        return value.trim().replaceAll("\\s+", " ");
    }

    private static List<String> canonicalAll(List<String> types) {
        List<String> result = new ArrayList<>();
        for (String type : types) {
            String normalized = normalize(type);
            if (normalized != null && result.stream()
                    .noneMatch(existing -> existing.equalsIgnoreCase(normalized))) {
                result.add(normalized);
            }
        }
        return result;
    }

    /** Catalog spelling when the name matches one, otherwise the custom name as typed. */
    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.trim().replaceAll("\\s+", " ");
        if (cleaned.isEmpty()) {
            return null;
        }
        for (String type : CATALOG) {
            if (type.equalsIgnoreCase(cleaned)) {
                return type;
            }
        }
        return cleaned.length() > MAX_NAME_LENGTH ? null : cleaned;
    }
}
