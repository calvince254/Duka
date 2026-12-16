package duka.calpectechnologies.co.ke.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import duka.calpectechnologies.co.ke.entity.AiConfig;
import duka.calpectechnologies.co.ke.exception.AiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Provider-agnostic, non-streaming chat client. Supports OpenAI (and any
 * OpenAI-compatible /chat/completions server), Google Gemini and Anthropic.
 * Extra JSON configured per model is deep-merged into the request body.
 */
@Component
@Slf4j
public class AiProviderClient {

    public static final String OPENAI = "OPENAI";
    public static final String OPENAI_COMPATIBLE = "OPENAI_COMPATIBLE";
    public static final String GEMINI = "GEMINI";
    public static final String ANTHROPIC = "ANTHROPIC";

    public static final String DEFAULT_OPENAI_URL = "https://api.openai.com/v1";
    public static final String DEFAULT_GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta";
    public static final String DEFAULT_ANTHROPIC_URL = "https://api.anthropic.com/v1";

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 60_000;

    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public record ChatTurn(String role, String content) {
    }

    public AiProviderClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(READ_TIMEOUT_MS);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public String complete(AiConfig config, String apiKey, String systemPrompt,
                           List<ChatTurn> turns, int maxTokens) {
        String provider = config.getProvider() == null ? "" : config.getProvider().trim().toUpperCase();
        List<ChatTurn> safeTurns = turns == null || turns.isEmpty()
                ? List.of(new ChatTurn("user", "Hello"))
                : turns;
        return switch (provider) {
            case OPENAI, OPENAI_COMPATIBLE -> completeOpenAi(config, apiKey, systemPrompt, safeTurns, maxTokens);
            case GEMINI -> completeGemini(config, apiKey, systemPrompt, safeTurns, maxTokens);
            case ANTHROPIC -> completeAnthropic(config, apiKey, systemPrompt, safeTurns, maxTokens);
            default -> throw new AiException(HttpStatus.BAD_REQUEST, "AI_BAD_CONFIG",
                    "Unsupported AI provider: " + provider);
        };
    }

    public static String effectiveBaseUrl(AiConfig config) {
        String configured = config.getBaseUrl() == null ? "" : config.getBaseUrl().trim();
        if (!configured.isEmpty()) {
            return configured;
        }
        String provider = config.getProvider() == null ? "" : config.getProvider().trim().toUpperCase();
        return switch (provider) {
            case OPENAI -> DEFAULT_OPENAI_URL;
            case GEMINI -> DEFAULT_GEMINI_URL;
            case ANTHROPIC -> DEFAULT_ANTHROPIC_URL;
            default -> "";
        };
    }

    private String completeOpenAi(AiConfig config, String apiKey, String systemPrompt,
                                  List<ChatTurn> turns, int maxTokens) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.getModel());
        List<Map<String, String>> messages = new ArrayList<>();
        if (hasText(systemPrompt)) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        for (ChatTurn turn : turns) {
            messages.add(Map.of("role", turn.role(), "content", turn.content()));
        }
        body.put("messages", messages);
        body.put("max_tokens", maxTokens);
        mergeExtra(body, config);

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Bearer " + apiKey);
        String label = OPENAI_COMPATIBLE.equalsIgnoreCase(config.getProvider())
                ? "The AI provider" : "OpenAI";
        String raw = postJson(openAiUrl(config), headers, body, label);
        try {
            JsonNode root = objectMapper.readTree(raw);
            JsonNode message = root.path("choices").path(0).path("message").path("content");
            String reply = textOf(message);
            if (isBlank(reply)) {
                String finish = root.path("choices").path(0).path("finish_reason").asText("");
                throw new AiException(HttpStatus.BAD_GATEWAY, "AI_BAD_RESPONSE",
                        label + " returned an empty reply"
                                + (finish.isBlank() ? "." : " (finish reason: " + finish + ")."));
            }
            return reply.trim();
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException(HttpStatus.BAD_GATEWAY, "AI_BAD_RESPONSE",
                    label + " returned a response that could not be read.");
        }
    }

    private String completeGemini(AiConfig config, String apiKey, String systemPrompt,
                                  List<ChatTurn> turns, int maxTokens) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (hasText(systemPrompt)) {
            body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))));
        }
        List<Map<String, Object>> contents = new ArrayList<>();
        for (ChatTurn turn : turns) {
            contents.add(Map.of(
                    "role", "assistant".equals(turn.role()) ? "model" : "user",
                    "parts", List.of(Map.of("text", turn.content()))));
        }
        body.put("contents", contents);
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("maxOutputTokens", maxTokens);
        body.put("generationConfig", generationConfig);
        mergeExtra(body, config);

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-goog-api-key", apiKey);
        String raw = postJson(geminiUrl(config), headers, body, "Gemini");
        try {
            JsonNode root = objectMapper.readTree(raw);
            StringBuilder reply = new StringBuilder();
            for (JsonNode part : root.path("candidates").path(0).path("content").path("parts")) {
                String text = part.path("text").asText("");
                if (!text.isEmpty()) {
                    if (reply.length() > 0) {
                        reply.append('\n');
                    }
                    reply.append(text);
                }
            }
            if (reply.length() == 0) {
                String blocked = root.path("promptFeedback").path("blockReason").asText("");
                String finish = root.path("candidates").path(0).path("finishReason").asText("");
                String reason = !blocked.isBlank() ? "blocked (" + blocked + ")"
                        : !finish.isBlank() ? "finish reason: " + finish : "empty reply";
                throw new AiException(HttpStatus.BAD_GATEWAY, "AI_BAD_RESPONSE",
                        "Gemini returned no text (" + reason + ").");
            }
            return reply.toString().trim();
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException(HttpStatus.BAD_GATEWAY, "AI_BAD_RESPONSE",
                    "Gemini returned a response that could not be read.");
        }
    }

    private String completeAnthropic(AiConfig config, String apiKey, String systemPrompt,
                                     List<ChatTurn> turns, int maxTokens) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.getModel());
        body.put("max_tokens", maxTokens);
        if (hasText(systemPrompt)) {
            body.put("system", systemPrompt);
        }
        List<Map<String, String>> messages = new ArrayList<>();
        for (ChatTurn turn : turns) {
            messages.add(Map.of("role", turn.role(), "content", turn.content()));
        }
        body.put("messages", messages);
        mergeExtra(body, config);

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-api-key", apiKey);
        headers.put("anthropic-version", "2023-06-01");
        String raw = postJson(anthropicUrl(config), headers, body, "Anthropic");
        try {
            JsonNode root = objectMapper.readTree(raw);
            StringBuilder reply = new StringBuilder();
            for (JsonNode block : root.path("content")) {
                if ("text".equals(block.path("type").asText())) {
                    String text = block.path("text").asText("");
                    if (!text.isEmpty()) {
                        if (reply.length() > 0) {
                            reply.append('\n');
                        }
                        reply.append(text);
                    }
                }
            }
            if (reply.length() == 0) {
                String stop = root.path("stop_reason").asText("");
                throw new AiException(HttpStatus.BAD_GATEWAY, "AI_BAD_RESPONSE",
                        "Anthropic returned no text"
                                + (stop.isBlank() ? "." : " (stop reason: " + stop + ")."));
            }
            return reply.toString().trim();
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiException(HttpStatus.BAD_GATEWAY, "AI_BAD_RESPONSE",
                    "Anthropic returned a response that could not be read.");
        }
    }

    private String postJson(String url, Map<String, String> headers, Map<String, Object> body, String label) {
        try {
            ResponseEntity<String> response = restClient.post()
                    .uri(url)
                    .headers(httpHeaders -> headers.forEach(httpHeaders::set))
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(String.class);
            String raw = response.getBody();
            if (raw == null || raw.isBlank()) {
                throw new AiException(HttpStatus.BAD_GATEWAY, "AI_BAD_RESPONSE",
                        label + " returned an empty response.");
            }
            return raw;
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            String detail = extractProviderError(ex.getResponseBodyAsString());
            throw new AiException(HttpStatus.BAD_GATEWAY, "AI_PROVIDER_ERROR",
                    label + " returned HTTP " + status + (detail == null ? "." : ": " + detail));
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("{} request failed: {}", label, ex.getMessage());
            throw new AiException(HttpStatus.BAD_GATEWAY, "AI_PROVIDER_ERROR",
                    "Could not reach " + label + ". Check the base URL, network connection and API key.");
        }
    }

    private String openAiUrl(AiConfig config) {
        String base = stripTrailingSlash(effectiveBaseUrl(config));
        if (base.endsWith("/chat/completions")) {
            return base;
        }
        return base + "/chat/completions";
    }

    private String geminiUrl(AiConfig config) {
        String base = stripTrailingSlash(effectiveBaseUrl(config));
        if (base.contains(":generateContent")) {
            return base;
        }
        String model = config.getModel() == null ? "" : config.getModel().trim();
        if (model.startsWith("models/")) {
            model = model.substring("models/".length());
        }
        return base + (base.endsWith("/models") ? "/" : "/models/") + model + ":generateContent";
    }

    private String anthropicUrl(AiConfig config) {
        String base = stripTrailingSlash(effectiveBaseUrl(config));
        return base.endsWith("/messages") ? base : base + "/messages";
    }

    private static String stripTrailingSlash(String value) {
        String result = value == null ? "" : value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private void mergeExtra(Map<String, Object> target, AiConfig config) {
        if (config.getExtraJson() == null || config.getExtraJson().isBlank()) {
            return;
        }
        try {
            Map<String, Object> extra = objectMapper.readValue(
                    config.getExtraJson(), new TypeReference<LinkedHashMap<String, Object>>() {});
            deepMerge(target, extra);
        } catch (Exception ex) {
            throw new AiException(HttpStatus.BAD_REQUEST, "AI_BAD_CONFIG",
                    "Extra settings for this model are not a valid JSON object.");
        }
    }

    @SuppressWarnings("unchecked")
    private static void deepMerge(Map<String, Object> target, Map<String, Object> extra) {
        for (Map.Entry<String, Object> entry : extra.entrySet()) {
            Object current = target.get(entry.getKey());
            if (current instanceof Map<?, ?> currentMap && entry.getValue() instanceof Map<?, ?> extraMap) {
                deepMerge((Map<String, Object>) currentMap, (Map<String, Object>) extraMap);
            } else {
                target.put(entry.getKey(), entry.getValue());
            }
        }
    }

    private String textOf(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "";
        }
        if (node.isTextual()) {
            return node.asText();
        }
        if (node.isArray()) {
            StringBuilder text = new StringBuilder();
            for (JsonNode part : node) {
                if (part.isTextual()) {
                    text.append(part.asText());
                } else if (part.has("text")) {
                    text.append(part.path("text").asText(""));
                }
            }
            return text.toString();
        }
        return node.asText("");
    }

    private String extractProviderError(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(raw);
            JsonNode error = root.path("error");
            String message = error.isObject()
                    ? error.path("message").asText("")
                    : error.asText("");
            if (message.isBlank()) {
                message = root.path("message").asText("");
            }
            if (!message.isBlank()) {
                return truncate(message.replaceAll("\\s+", " ").trim(), 300);
            }
        } catch (Exception ignored) {
            // Fall through to the raw body.
        }
        return truncate(raw.replaceAll("\\s+", " ").trim(), 300);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }
}
