package duka.calpectechnologies.co.ke.util;

import java.util.Map;

/**
 * Turns the optional client hints sent at sign-in (device label and IANA
 * timezone) into short display strings for the active-session notice.
 */
public final class SessionClientInfo {

    private static final int MAX_DEVICE = 120;
    private static final int MAX_CLIENT_ID = 64;
    private static final int MAX_LOCATION = 120;

    private static final Map<String, String> TIMEZONE_PLACES = Map.ofEntries(
            Map.entry("Africa/Nairobi", "Nairobi, Kenya"),
            Map.entry("Africa/Kampala", "Kampala, Uganda"),
            Map.entry("Africa/Dar_es_Salaam", "Dar es Salaam, Tanzania"),
            Map.entry("Africa/Kigali", "Kigali, Rwanda"),
            Map.entry("Africa/Addis_Ababa", "Addis Ababa, Ethiopia"),
            Map.entry("Africa/Mogadishu", "Mogadishu, Somalia"),
            Map.entry("Africa/Juba", "Juba, South Sudan"),
            Map.entry("Africa/Khartoum", "Khartoum, Sudan"),
            Map.entry("Africa/Cairo", "Cairo, Egypt"),
            Map.entry("Africa/Lagos", "Lagos, Nigeria"),
            Map.entry("Africa/Accra", "Accra, Ghana"),
            Map.entry("Africa/Johannesburg", "Johannesburg, South Africa"),
            Map.entry("Africa/Harare", "Harare, Zimbabwe"),
            Map.entry("Africa/Lusaka", "Lusaka, Zambia"),
            Map.entry("Africa/Maputo", "Maputo, Mozambique"),
            Map.entry("Africa/Abidjan", "Abidjan, Ivory Coast"),
            Map.entry("Africa/Dakar", "Dakar, Senegal"),
            Map.entry("Africa/Douala", "Douala, Cameroon"),
            Map.entry("Africa/Kinshasa", "Kinshasa, DR Congo"),
            Map.entry("Africa/Gaborone", "Gaborone, Botswana"),
            Map.entry("Africa/Windhoek", "Windhoek, Namibia"),
            Map.entry("Africa/Casablanca", "Casablanca, Morocco"),
            Map.entry("Africa/Algiers", "Algiers, Algeria"),
            Map.entry("Africa/Tunis", "Tunis, Tunisia"),
            Map.entry("Europe/London", "London, United Kingdom"),
            Map.entry("Europe/Dublin", "Dublin, Ireland"),
            Map.entry("Europe/Paris", "Paris, France"),
            Map.entry("Europe/Berlin", "Berlin, Germany"),
            Map.entry("Europe/Madrid", "Madrid, Spain"),
            Map.entry("Europe/Rome", "Rome, Italy"),
            Map.entry("Europe/Amsterdam", "Amsterdam, Netherlands"),
            Map.entry("Europe/Brussels", "Brussels, Belgium"),
            Map.entry("Europe/Zurich", "Zurich, Switzerland"),
            Map.entry("Europe/Stockholm", "Stockholm, Sweden"),
            Map.entry("Europe/Oslo", "Oslo, Norway"),
            Map.entry("Europe/Copenhagen", "Copenhagen, Denmark"),
            Map.entry("Europe/Warsaw", "Warsaw, Poland"),
            Map.entry("Europe/Lisbon", "Lisbon, Portugal"),
            Map.entry("Europe/Athens", "Athens, Greece"),
            Map.entry("Europe/Istanbul", "Istanbul, Turkey"),
            Map.entry("Europe/Moscow", "Moscow, Russia"),
            Map.entry("America/New_York", "New York, United States"),
            Map.entry("America/Chicago", "Chicago, United States"),
            Map.entry("America/Denver", "Denver, United States"),
            Map.entry("America/Los_Angeles", "Los Angeles, United States"),
            Map.entry("America/Toronto", "Toronto, Canada"),
            Map.entry("America/Vancouver", "Vancouver, Canada"),
            Map.entry("America/Sao_Paulo", "Sao Paulo, Brazil"),
            Map.entry("Asia/Dubai", "Dubai, United Arab Emirates"),
            Map.entry("Asia/Riyadh", "Riyadh, Saudi Arabia"),
            Map.entry("Asia/Kolkata", "New Delhi, India"),
            Map.entry("Asia/Calcutta", "New Delhi, India"),
            Map.entry("Asia/Karachi", "Karachi, Pakistan"),
            Map.entry("Asia/Dhaka", "Dhaka, Bangladesh"),
            Map.entry("Asia/Bangkok", "Bangkok, Thailand"),
            Map.entry("Asia/Singapore", "Singapore"),
            Map.entry("Asia/Hong_Kong", "Hong Kong"),
            Map.entry("Asia/Shanghai", "Shanghai, China"),
            Map.entry("Asia/Tokyo", "Tokyo, Japan"),
            Map.entry("Asia/Seoul", "Seoul, South Korea"),
            Map.entry("Asia/Jakarta", "Jakarta, Indonesia"),
            Map.entry("Asia/Manila", "Manila, Philippines"),
            Map.entry("Asia/Kuala_Lumpur", "Kuala Lumpur, Malaysia"),
            Map.entry("Australia/Sydney", "Sydney, Australia"),
            Map.entry("Australia/Melbourne", "Melbourne, Australia"),
            Map.entry("Pacific/Auckland", "Auckland, New Zealand")
    );

    private SessionClientInfo() {}

    public static String cleanClientId(String clientId) {
        return clean(clientId, MAX_CLIENT_ID);
    }

    /** Prefers the label sent by the client, falling back to parsing the User-Agent. */
    public static String deviceLabel(String clientDevice, String userAgent) {
        String cleaned = clean(clientDevice, MAX_DEVICE);
        if (cleaned != null) {
            return cleaned;
        }
        String ua = userAgent == null ? "" : userAgent;
        String browser = browserName(ua);
        String os = osName(ua);
        if (browser != null && os != null) {
            return browser + " on " + os;
        }
        if (os != null) {
            return os;
        }
        if (browser != null) {
            return browser;
        }
        return "Unknown device";
    }

    /** Approximate place name from the IANA timezone; null when unknown. */
    public static String location(String timezone) {
        String tz = clean(timezone, 64);
        if (tz == null) {
            return null;
        }
        String mapped = TIMEZONE_PLACES.get(tz);
        if (mapped != null) {
            return clean(mapped, MAX_LOCATION);
        }
        int slash = tz.lastIndexOf('/');
        String city = (slash >= 0 ? tz.substring(slash + 1) : tz).replace('_', ' ').trim();
        if (city.isEmpty() || city.equalsIgnoreCase("UTC") || city.equalsIgnoreCase("GMT")) {
            return null;
        }
        return clean(city, MAX_LOCATION);
    }

    private static String browserName(String ua) {
        if (ua.contains("Edg/") || ua.contains("EdgA/") || ua.contains("EdgiOS/")) return "Edge";
        if (ua.contains("OPR/") || ua.contains("Opera")) return "Opera";
        if (ua.contains("Chrome/") || ua.contains("CriOS/")) return "Chrome";
        if (ua.contains("Firefox/") || ua.contains("FxiOS/")) return "Firefox";
        if (ua.contains("Safari/") && ua.contains("Version/")) return "Safari";
        return null;
    }

    private static String osName(String ua) {
        if (ua.contains("Android")) return "Android";
        if (ua.contains("iPhone") || ua.contains("iPad") || ua.contains("iPod")) return "iOS";
        if (ua.contains("Windows")) return "Windows";
        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) return "macOS";
        if (ua.contains("Linux")) return "Linux";
        return null;
    }

    private static String clean(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        return cleaned.length() > maxLength ? cleaned.substring(0, maxLength).trim() : cleaned;
    }
}
