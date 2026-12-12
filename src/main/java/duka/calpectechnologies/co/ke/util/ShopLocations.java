package duka.calpectechnologies.co.ke.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import duka.calpectechnologies.co.ke.dto.ShopLocation;
import duka.calpectechnologies.co.ke.exception.BadRequestException;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Reads and writes the shop locations stored as a JSON array on tenant settings. */
public final class ShopLocations {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private static final Pattern PHONE_LIKE = Pattern.compile("[oO0-9+()\\-.\\s]+");

    private ShopLocations() {
    }

    public static List<ShopLocation> read(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<ShopLocation> locations = MAPPER.readValue(json, new TypeReference<List<ShopLocation>>() { });
            return locations == null ? List.of() : normalize(locations);
        } catch (Exception invalid) {
            return List.of();
        }
    }

    public static String write(List<ShopLocation> locations) {
        try {
            return MAPPER.writeValueAsString(locations == null ? List.of() : locations);
        } catch (Exception impossible) {
            throw new BadRequestException("Shop locations could not be saved. Check the entries and try again.");
        }
    }

    /**
     * Rows created before the per-branch phone field stored the number in the address
     * column; move clearly phone-like values across so both the admin page and the
     * public store show them as contacts.
     */
    public static List<ShopLocation> normalize(List<ShopLocation> locations) {
        if (locations == null || locations.isEmpty()) {
            return List.of();
        }
        List<ShopLocation> normalized = new ArrayList<>(locations.size());
        for (ShopLocation location : locations) {
            if (location == null) {
                continue;
            }
            String address = location.getAddress() == null ? null : location.getAddress().trim();
            String phone = location.getPhone() == null ? null : location.getPhone().trim();
            if ((phone == null || phone.isEmpty()) && looksLikePhone(address)) {
                normalized.add(new ShopLocation(location.getName(), null, address));
            } else {
                normalized.add(location);
            }
        }
        return normalized;
    }

    private static boolean looksLikePhone(String value) {
        if (value == null || value.length() < 5 || value.length() > 25) {
            return false;
        }
        if (!PHONE_LIKE.matcher(value).matches()) {
            return false;
        }
        long digits = value.chars().filter(Character::isDigit).count();
        return digits >= 2;
    }
}
