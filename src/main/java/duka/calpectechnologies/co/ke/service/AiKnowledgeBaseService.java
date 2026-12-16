package duka.calpectechnologies.co.ke.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Loads the assistant's product knowledge base from classpath:ai/kb/*.md.
 * Each file has simple "key: value" headers, a "---" line, then Markdown body.
 * Articles are filtered by the signed-in user's permission keys before they
 * can ever reach the model.
 */
@Service
@Slf4j
public class AiKnowledgeBaseService {

    private static final int MIN_TOKEN_LENGTH = 3;

    public record Article(
            String id,
            String module,
            String permission,
            List<String> screens,
            String title,
            List<String> keywords,
            String content
    ) {
    }

    private final List<Article> articles;

    public AiKnowledgeBaseService() {
        this.articles = load();
    }

    public List<Article> all() {
        return articles;
    }

    /**
     * Permission check for an article. permission is blank (everyone),
     * "any:<prefix>" (any permission starting with prefix), or one or more
     * exact keys separated by "|".
     */
    public boolean canView(Article article, Set<String> permissions) {
        String required = article.permission();
        if (required == null || required.isBlank()) {
            return true;
        }
        Set<String> granted = permissions == null ? Set.of() : permissions;
        for (String part : required.split("\\|")) {
            String rule = part.trim();
            if (rule.isEmpty()) {
                continue;
            }
            if (rule.startsWith("any:")) {
                String prefix = rule.substring(4).trim();
                if (granted.stream().anyMatch(key -> key.startsWith(prefix))) {
                    return true;
                }
            } else if (granted.contains(rule)) {
                return true;
            }
        }
        return false;
    }

    public List<Article> visibleTo(Set<String> permissions) {
        return articles.stream().filter(article -> canView(article, permissions)).toList();
    }

    /**
     * Picks the most relevant articles the user is allowed to see. Falls back to
     * general onboarding articles when nothing matches.
     */
    public List<Article> relevant(String query, String screenContext, Set<String> permissions, int limit) {
        List<Article> visible = visibleTo(permissions);
        if (visible.isEmpty() || limit <= 0) {
            return List.of();
        }
        String queryNorm = normalize(query);
        String screenNorm = normalize(screenContext);
        List<String> tokens = tokenize(query);

        record Scored(Article article, int score) {
        }
        List<Scored> scored = new ArrayList<>();
        for (Article article : visible) {
            int score = 0;
            String titleNorm = normalize(article.title());
            for (String keyword : article.keywords()) {
                String k = normalize(keyword);
                if (k.length() < 2) {
                    continue;
                }
                if (queryNorm.contains(k)) {
                    score += k.contains(" ") ? 4 : 2;
                }
            }
            if (!titleNorm.isEmpty() && queryNorm.contains(titleNorm)) {
                score += 5;
            }
            for (String token : tokens) {
                if (titleNorm.contains(token)) {
                    score += 2;
                }
                if (article.module() != null && article.module().toLowerCase(Locale.ROOT).contains(token)) {
                    score += 1;
                }
                for (String keyword : article.keywords()) {
                    if (normalize(keyword).contains(token)) {
                        score += 1;
                        break;
                    }
                }
            }
            if (!screenNorm.isEmpty()) {
                for (String screen : article.screens()) {
                    String s = normalize(screen);
                    if (!s.isEmpty() && screenNorm.contains(s)) {
                        score += 4;
                    }
                }
                if (article.module() != null && !article.module().isBlank()
                        && screenNorm.contains(normalize(article.module()))) {
                    score += 2;
                }
            }
            if (score > 0) {
                scored.add(new Scored(article, score));
            }
        }
        scored.sort(Comparator.comparingInt(Scored::score).reversed());
        List<Article> picked = new ArrayList<>();
        for (Scored entry : scored) {
            if (picked.size() >= limit) {
                break;
            }
            picked.add(entry.article());
        }
        if (picked.isEmpty()) {
            for (Article article : visible) {
                if (picked.size() >= limit) {
                    break;
                }
                if ("general".equalsIgnoreCase(article.module())) {
                    picked.add(article);
                }
            }
        }
        return picked;
    }

    private List<Article> load() {
        List<Article> loaded = new ArrayList<>();
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:ai/kb/*.md");
            Arrays.sort(resources, Comparator.comparing(
                    resource -> resource.getFilename() == null ? "" : resource.getFilename()));
            for (Resource resource : resources) {
                try (Reader reader = new BufferedReader(new InputStreamReader(
                        resource.getInputStream(), StandardCharsets.UTF_8))) {
                    Article article = parse(reader);
                    if (article != null) {
                        loaded.add(article);
                    }
                } catch (Exception ex) {
                    log.warn("Skipping AI knowledge file {}: {}", resource.getFilename(), ex.getMessage());
                }
            }
        } catch (Exception ex) {
            log.warn("Could not load the AI knowledge base: {}", ex.getMessage());
        }
        if (loaded.isEmpty()) {
            log.warn("AI knowledge base is empty; using a minimal fallback article");
            loaded.add(new Article(
                    "fallback", "general", null, List.of(), "Calpex Duka help",
                    List.of("help", "support", "calpex duka"),
                    "Calpex Duka is a shop management system. Ask about a screen you can see, or contact your shop owner or Calpex support when you are stuck."));
        } else {
            log.info("Loaded {} AI knowledge base article(s)", loaded.size());
        }
        return List.copyOf(loaded);
    }

    private Article parse(Reader reader) throws IOException {
        Map<String, String> header = new LinkedHashMap<>();
        StringBuilder body = new StringBuilder();
        boolean inBody = false;
        String line;
        BufferedReader buffered = reader instanceof BufferedReader br ? br : new BufferedReader(reader);
        while ((line = buffered.readLine()) != null) {
            if (!inBody) {
                if (line.trim().equals("---")) {
                    inBody = true;
                    continue;
                }
                int sep = line.indexOf(':');
                if (sep > 0) {
                    header.put(line.substring(0, sep).trim().toLowerCase(Locale.ROOT),
                            line.substring(sep + 1).trim());
                }
            } else {
                body.append(line).append('\n');
            }
        }
        String content = body.toString().trim();
        if (!inBody || content.isEmpty()) {
            return null;
        }
        String title = header.getOrDefault("title", "Help");
        String id = header.getOrDefault("id", "");
        if (id.isBlank()) {
            id = normalize(title).replace(' ', '-');
        }
        return new Article(
                id,
                emptyToNull(header.get("module")),
                emptyToNull(header.get("permission")),
                splitList(header.get("screens")),
                title,
                splitList(header.get("keywords")),
                content);
    }

    private static List<String> splitList(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String part : value.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9:/_-]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static List<String> tokenize(String value) {
        String norm = normalize(value);
        if (norm.isEmpty()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        for (String token : norm.split(" ")) {
            if (token.length() >= MIN_TOKEN_LENGTH) {
                tokens.add(token);
            }
        }
        return tokens;
    }
}
