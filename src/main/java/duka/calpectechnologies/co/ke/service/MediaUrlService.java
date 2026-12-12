package duka.calpectechnologies.co.ke.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Builds absolute URLs for uploaded media. Behind the TLS-terminating proxy the
 * request arrives as plain HTTP, so the forwarded scheme (or the configured
 * HTTPS public origin) is used instead of the scheme the servlet sees.
 */
@Component
public class MediaUrlService {

    private final String frontendBaseUrl;

    public MediaUrlService(
            @Value("${app.frontend.base-url:http://localhost:4200}") String frontendBaseUrl) {
        this.frontendBaseUrl = frontendBaseUrl;
    }

    public String absolute(String path) {
        String normalized = path.startsWith("/") ? path : "/" + path;
        String forwardedProto = forwardedProto();
        if (forwardedProto != null) {
            String origin = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .scheme(forwardedProto)
                    .build()
                    .toUriString();
            return origin + normalized;
        }
        String url = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(normalized)
                .toUriString();
        // No forwarded header: if the proxy strips it, fall back to the public
        // HTTPS origin the frontend is served from rather than emitting http://.
        if (url.startsWith("http://") && frontendBaseUrl.startsWith("https://")) {
            return trimTrailingSlash(frontendBaseUrl) + normalized;
        }
        return url;
    }

    private static String forwardedProto() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            String header = attrs.getRequest().getHeader("X-Forwarded-Proto");
            if (header != null && !header.isBlank()) {
                String first = header.split(",")[0].trim();
                return first.isEmpty() ? null : first;
            }
        }
        return null;
    }

    private static String trimTrailingSlash(String value) {
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '/') {
            end--;
        }
        return value.substring(0, end);
    }
}
