package duka.calpectechnologies.co.ke.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import duka.calpectechnologies.co.ke.dto.AiConfigRequest;
import duka.calpectechnologies.co.ke.dto.AiConfigResponse;
import duka.calpectechnologies.co.ke.dto.AiConfigTestResponse;
import duka.calpectechnologies.co.ke.dto.AiProviderInfo;
import duka.calpectechnologies.co.ke.entity.AiConfig;
import duka.calpectechnologies.co.ke.exception.AiException;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.AiConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiConfigService {

    private static final List<AiProviderInfo> PROVIDERS = List.of(
            AiProviderInfo.builder()
                    .key(AiProviderClient.OPENAI)
                    .label("OpenAI")
                    .defaultBaseUrl(AiProviderClient.DEFAULT_OPENAI_URL)
                    .defaultModel("gpt-4o-mini")
                    .keyPlaceholder("sk-...")
                    .notes("Uses OpenAI's Chat Completions endpoint. Leave the base URL blank for the default.")
                    .baseUrlOptional(true)
                    .build(),
            AiProviderInfo.builder()
                    .key(AiProviderClient.OPENAI_COMPATIBLE)
                    .label("OpenAI-compatible")
                    .defaultBaseUrl("")
                    .defaultModel("")
                    .keyPlaceholder("provider API key")
                    .notes("Any server that exposes an OpenAI-style /chat/completions API (Groq, Mistral, OpenRouter, Ollama, LM Studio, etc.). Enter its base URL, e.g. https://api.groq.com/openai/v1 or http://localhost:11434/v1.")
                    .baseUrlRequired(true)
                    .build(),
            AiProviderInfo.builder()
                    .key(AiProviderClient.GEMINI)
                    .label("Google Gemini")
                    .defaultBaseUrl(AiProviderClient.DEFAULT_GEMINI_URL)
                    .defaultModel("gemini-2.0-flash")
                    .keyPlaceholder("AIza...")
                    .notes("Calls models/{model}:generateContent with the x-goog-api-key header. Leave the base URL blank for the default.")
                    .baseUrlOptional(true)
                    .build(),
            AiProviderInfo.builder()
                    .key(AiProviderClient.ANTHROPIC)
                    .label("Anthropic Claude")
                    .defaultBaseUrl(AiProviderClient.DEFAULT_ANTHROPIC_URL)
                    .defaultModel("claude-3-5-haiku-latest")
                    .keyPlaceholder("sk-ant-...")
                    .notes("Uses the Anthropic Messages API with x-api-key and anthropic-version headers. Leave the base URL blank for the default.")
                    .baseUrlOptional(true)
                    .build()
    );

    private final AiConfigRepository configRepository;
    private final AiSecretCipher cipher;
    private final AiProviderClient providerClient;
    private final ObjectMapper objectMapper;
    private final AuditLogService auditLogService;

    public record ActiveAiConfig(AiConfig config, String apiKey) {
    }

    @Transactional(readOnly = true)
    public List<AiConfigResponse> list() {
        return configRepository.findAllByOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    public List<AiProviderInfo> providers() {
        return PROVIDERS;
    }

    @Transactional
    public AiConfigResponse create(AiConfigRequest request) {
        String provider = normalizeProvider(request.getProvider());
        String name = requireText(request.getName(), "Give this configuration a name.");
        String model = requireText(request.getModel(), "Enter the model name.");
        String baseUrl = validateBaseUrl(provider, request.getBaseUrl());
        String apiKey = request.getApiKey() == null ? "" : request.getApiKey().trim();
        if (apiKey.isEmpty()) {
            throw new BadRequestException("Enter the API key for this provider.");
        }
        String extraJson = validateExtraJson(request.getExtraJson());

        boolean wantActive = Boolean.TRUE.equals(request.getActive());
        if (wantActive) {
            deactivateAllExcept(null);
        }
        AiConfig config = AiConfig.builder()
                .name(name)
                .provider(provider)
                .baseUrl(baseUrl)
                .model(model)
                .apiKeyEncrypted(cipher.encrypt(apiKey))
                .apiKeyHint(hintFor(apiKey))
                .extraJson(extraJson)
                .active(wantActive)
                .build();
        AiConfig saved = configRepository.save(config);
        auditLogService.recordPlatformAction("ai-config", saved.getId(), "CREATE",
                "AI configuration \"" + saved.getName() + "\" added",
                null, snapshot(saved));
        return toResponse(saved);
    }

    @Transactional
    public AiConfigResponse update(Long id, AiConfigRequest request) {
        AiConfig config = find(id);
        Map<String, Object> before = snapshot(config);

        String provider = normalizeProvider(request.getProvider());
        String name = requireText(request.getName(), "Give this configuration a name.");
        String model = requireText(request.getModel(), "Enter the model name.");
        String baseUrl = validateBaseUrl(provider, request.getBaseUrl());
        String extraJson = validateExtraJson(request.getExtraJson());

        config.setName(name);
        config.setProvider(provider);
        config.setBaseUrl(baseUrl);
        config.setModel(model);
        config.setExtraJson(extraJson);

        String apiKey = request.getApiKey() == null ? "" : request.getApiKey().trim();
        if (!apiKey.isEmpty()) {
            config.setApiKeyEncrypted(cipher.encrypt(apiKey));
            config.setApiKeyHint(hintFor(apiKey));
        }

        if (Boolean.TRUE.equals(request.getActive())) {
            deactivateAllExcept(id);
            config.setActive(true);
        } else if (Boolean.FALSE.equals(request.getActive())) {
            config.setActive(false);
        }
        AiConfig saved = configRepository.save(config);
        auditLogService.recordPlatformAction("ai-config", saved.getId(), "UPDATE",
                "AI configuration \"" + saved.getName() + "\" updated",
                before, snapshot(saved));
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        AiConfig config = find(id);
        Map<String, Object> before = snapshot(config);
        configRepository.delete(config);
        auditLogService.recordPlatformAction("ai-config", id, "DELETE",
                "AI configuration \"" + config.getName() + "\" deleted",
                before, snapshot(config));
    }

    @Transactional
    public AiConfigResponse activate(Long id) {
        AiConfig config = find(id);
        boolean wasActive = config.isActive();
        deactivateAllExcept(id);
        config.setActive(true);
        AiConfig saved = configRepository.save(config);
        auditLogService.recordPlatformAction("ai-config", id, "ACTIVATE",
                "AI configuration \"" + saved.getName() + "\" set as the active model",
                Map.of("name", saved.getName(), "active", wasActive),
                Map.of("name", saved.getName(), "active", true));
        return toResponse(saved);
    }

    @Transactional
    public AiConfigResponse deactivate(Long id) {
        AiConfig config = find(id);
        boolean wasActive = config.isActive();
        config.setActive(false);
        AiConfig saved = configRepository.save(config);
        auditLogService.recordPlatformAction("ai-config", id, "DEACTIVATE",
                "AI configuration \"" + saved.getName() + "\" turned off",
                Map.of("name", saved.getName(), "active", wasActive),
                Map.of("name", saved.getName(), "active", false));
        return toResponse(saved);
    }

    @Transactional
    public AiConfigTestResponse test(Long id) {
        AiConfig config = find(id);
        long started = System.currentTimeMillis();
        boolean ok;
        String reply = null;
        String message;
        try {
            String apiKey = cipher.decrypt(config.getApiKeyEncrypted());
            reply = providerClient.complete(config, apiKey,
                    "You are a connectivity test. Reply with the single word OK.",
                    List.of(new AiProviderClient.ChatTurn("user", "Reply with OK.")), 24);
            ok = true;
            message = "Connection succeeded. " + providerLabel(config.getProvider()) + " replied.";
        } catch (AiException ex) {
            ok = false;
            message = ex.getMessage();
        } catch (Exception ex) {
            log.warn("AI configuration test failed for id {}: {}", id, ex.getMessage());
            ok = false;
            message = ex.getMessage() == null || ex.getMessage().isBlank()
                    ? "Connection failed." : ex.getMessage();
        }
        long latency = System.currentTimeMillis() - started;
        LocalDateTime testedAt = LocalDateTime.now();
        config.setLastTestStatus(ok ? "OK" : "FAILED");
        config.setLastTestMessage(truncate(message, 480));
        config.setLastTestAt(testedAt);
        configRepository.save(config);
        return AiConfigTestResponse.builder()
                .ok(ok)
                .status(ok ? "OK" : "FAILED")
                .message(message)
                .reply(reply)
                .latencyMs(latency)
                .testedAt(testedAt)
                .build();
    }

    /**
     * The single active model used for both assistants. Throws AI_NOT_CONFIGURED
     * when the platform admin has not enabled one yet.
     */
    @Transactional(readOnly = true)
    public ActiveAiConfig activeConfig() {
        AiConfig config = configRepository.findFirstByActiveTrueOrderByIdAsc()
                .orElseThrow(() -> new AiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "AI_NOT_CONFIGURED",
                        "The AI assistant is not set up yet. Please contact your platform administrator."));
        try {
            return new ActiveAiConfig(config, cipher.decrypt(config.getApiKeyEncrypted()));
        } catch (Exception ex) {
            log.warn("Active AI configuration {} could not be decrypted", config.getId());
            throw new AiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_NOT_CONFIGURED",
                    "The AI assistant is not set up correctly. Please contact your platform administrator.");
        }
    }

    private AiConfig find(Long id) {
        return configRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AI configuration", "id", id));
    }

    private void deactivateAllExcept(Long keepId) {
        for (AiConfig other : configRepository.findAllByActiveTrue()) {
            if (!Objects.equals(other.getId(), keepId)) {
                other.setActive(false);
                configRepository.save(other);
            }
        }
    }

    private String normalizeProvider(String value) {
        String provider = value == null ? "" : value.trim().toUpperCase();
        boolean known = PROVIDERS.stream().anyMatch(info -> info.getKey().equals(provider));
        if (!known) {
            throw new BadRequestException("Choose a supported provider (OpenAI, OpenAI-compatible, Google Gemini or Anthropic).");
        }
        return provider;
    }

    private String requireText(String value, String message) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            throw new BadRequestException(message);
        }
        return trimmed;
    }

    private String validateBaseUrl(String provider, String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            if (AiProviderClient.OPENAI_COMPATIBLE.equals(provider)) {
                throw new BadRequestException("Enter the base URL for the OpenAI-compatible provider, e.g. https://api.groq.com/openai/v1.");
            }
            return null;
        }
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new IllegalArgumentException("bad url");
            }
        } catch (Exception ex) {
            throw new BadRequestException("Enter a valid base URL starting with http:// or https://.");
        }
        return value;
    }

    private String validateExtraJson(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(value);
            if (node == null || !node.isObject()) {
                throw new BadRequestException("Extra settings must be a JSON object, for example {\"temperature\": 0.2}.");
            }
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Extra settings are not valid JSON. Use an object, for example {\"temperature\": 0.2}.");
        }
        return value;
    }

    private String hintFor(String apiKey) {
        if (apiKey.length() <= 4) {
            return "••••";
        }
        return "••••" + apiKey.substring(apiKey.length() - 4);
    }

    private Map<String, Object> snapshot(AiConfig config) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", config.getName());
        map.put("provider", config.getProvider());
        map.put("baseUrl", config.getBaseUrl());
        map.put("model", config.getModel());
        map.put("apiKeyHint", config.getApiKeyHint());
        map.put("extraJson", config.getExtraJson());
        map.put("active", config.isActive());
        return map;
    }

    private AiConfigResponse toResponse(AiConfig config) {
        return AiConfigResponse.builder()
                .id(config.getId())
                .name(config.getName())
                .provider(config.getProvider())
                .providerLabel(providerLabel(config.getProvider()))
                .baseUrl(config.getBaseUrl())
                .effectiveBaseUrl(AiProviderClient.effectiveBaseUrl(config))
                .model(config.getModel())
                .hasApiKey(config.getApiKeyEncrypted() != null && !config.getApiKeyEncrypted().isBlank())
                .apiKeyHint(config.getApiKeyHint())
                .extraJson(config.getExtraJson())
                .active(config.isActive())
                .lastTestStatus(config.getLastTestStatus())
                .lastTestMessage(config.getLastTestMessage())
                .lastTestAt(config.getLastTestAt())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }

    private String providerLabel(String key) {
        String normalized = key == null ? "" : key.trim().toUpperCase();
        return PROVIDERS.stream()
                .filter(info -> info.getKey().equals(normalized))
                .map(AiProviderInfo::getLabel)
                .findFirst()
                .orElse(normalized);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }
}
