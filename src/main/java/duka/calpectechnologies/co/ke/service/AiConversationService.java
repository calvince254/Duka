package duka.calpectechnologies.co.ke.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import duka.calpectechnologies.co.ke.dto.AssistantConversationResponse;
import duka.calpectechnologies.co.ke.dto.AssistantMessageResponse;
import duka.calpectechnologies.co.ke.dto.AssistantSuggestion;
import duka.calpectechnologies.co.ke.entity.AiConversation;
import duka.calpectechnologies.co.ke.entity.AiMessage;
import duka.calpectechnologies.co.ke.repository.AiConversationRepository;
import duka.calpectechnologies.co.ke.repository.AiMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Stores support and public assistant threads server-side. A thread stays open
 * until the user closes it or it has been idle for 10 minutes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiConversationService {

    public static final Duration INACTIVITY_TIMEOUT = Duration.ofMinutes(10);

    private static final int HISTORY_MESSAGE_LIMIT = 20;
    private static final int HISTORY_CHAR_LIMIT = 12_000;
    private static final int TITLE_LIMIT = 120;

    private final AiConversationRepository conversationRepository;
    private final AiMessageRepository messageRepository;
    private final ObjectMapper objectMapper;

    /**
     * Returns the conversation a new message should continue, or null when a
     * fresh conversation must be started. Stale or closed threads are never reused;
     * stale open threads are marked closed as INACTIVITY.
     */
    @Transactional
    public AiConversation findUsable(String scope, Long tenantId, Long userId, String publicId) {
        LocalDateTime now = LocalDateTime.now();
        AiConversation conversation = null;
        if (publicId != null && !publicId.isBlank()) {
            conversation = conversationRepository
                    .findFirstByPublicIdAndScope(publicId.trim(), scope).orElse(null);
            if (conversation != null && AiConversation.SCOPE_SUPPORT.equals(scope)
                    && !ownedBy(conversation, tenantId, userId)) {
                conversation = null;
            }
        }
        if (conversation == null && AiConversation.SCOPE_SUPPORT.equals(scope)) {
            conversation = conversationRepository
                    .findFirstByScopeAndTenantIdAndUserIdAndStatusOrderByLastActivityAtDesc(
                            scope, tenantId, userId, AiConversation.STATUS_OPEN)
                    .orElse(null);
        }
        if (conversation == null) {
            return null;
        }
        if (!AiConversation.STATUS_OPEN.equals(conversation.getStatus())) {
            return null;
        }
        if (isStale(conversation, now)) {
            markClosed(conversation, AiConversation.CLOSE_INACTIVITY, now);
            return null;
        }
        return conversation;
    }

    /** Last few turns of a conversation shaped for the provider client. */
    @Transactional(readOnly = true)
    public List<AiProviderClient.ChatTurn> historyTurns(Long conversationId) {
        if (conversationId == null) {
            return List.of();
        }
        List<AiMessage> all = messageRepository.findByConversationIdOrderByIdAsc(conversationId);
        LinkedList<AiMessage> picked = new LinkedList<>();
        int chars = 0;
        for (int i = all.size() - 1; i >= 0 && picked.size() < HISTORY_MESSAGE_LIMIT; i--) {
            AiMessage message = all.get(i);
            String content = message.getContent() == null ? "" : message.getContent();
            if (!picked.isEmpty() && chars + content.length() > HISTORY_CHAR_LIMIT) {
                break;
            }
            chars += content.length();
            picked.addFirst(message);
        }
        // Some providers require the trimmed history to start with a user turn.
        while (!picked.isEmpty() && AiMessage.ROLE_ASSISTANT.equals(picked.peekFirst().getRole())) {
            picked.removeFirst();
        }
        List<AiProviderClient.ChatTurn> turns = new ArrayList<>(picked.size());
        for (AiMessage message : picked) {
            String role = AiMessage.ROLE_USER.equals(message.getRole()) ? "user" : "assistant";
            turns.add(new AiProviderClient.ChatTurn(role,
                    message.getContent() == null ? "" : message.getContent()));
        }
        return turns;
    }

    @Transactional
    public AiConversation appendExchange(String scope, Long tenantId, Long userId, String publicId,
                                         String userMessage, String assistantReply,
                                         List<AssistantSuggestion> suggestions) {
        LocalDateTime now = LocalDateTime.now();
        AiConversation conversation = null;
        if (publicId != null && !publicId.isBlank()) {
            conversation = conversationRepository
                    .findFirstByPublicIdAndScope(publicId.trim(), scope).orElse(null);
            if (conversation != null && AiConversation.SCOPE_SUPPORT.equals(scope)
                    && !ownedBy(conversation, tenantId, userId)) {
                conversation = null;
            }
        }
        if (conversation == null && AiConversation.SCOPE_SUPPORT.equals(scope)) {
            conversation = conversationRepository
                    .findFirstByScopeAndTenantIdAndUserIdAndStatusOrderByLastActivityAtDesc(
                            scope, tenantId, userId, AiConversation.STATUS_OPEN)
                    .orElse(null);
        }
        if (conversation != null && AiConversation.STATUS_OPEN.equals(conversation.getStatus())
                && isStale(conversation, now)) {
            markClosed(conversation, AiConversation.CLOSE_INACTIVITY, now);
            conversation = null;
        }
        if (conversation != null && !AiConversation.STATUS_OPEN.equals(conversation.getStatus())) {
            conversation = null;
        }
        if (conversation == null) {
            conversation = conversationRepository.save(AiConversation.builder()
                    .publicId(UUID.randomUUID().toString())
                    .scope(scope)
                    .tenantId(tenantId)
                    .userId(userId)
                    .status(AiConversation.STATUS_OPEN)
                    .title(truncate(userMessage, TITLE_LIMIT))
                    .startedAt(now)
                    .lastActivityAt(now)
                    .build());
        } else {
            conversation.setLastActivityAt(now);
            if (conversation.getTitle() == null || conversation.getTitle().isBlank()) {
                conversation.setTitle(truncate(userMessage, TITLE_LIMIT));
            }
            conversation = conversationRepository.save(conversation);
        }

        messageRepository.save(AiMessage.builder()
                .conversationId(conversation.getId())
                .role(AiMessage.ROLE_USER)
                .content(userMessage)
                .createdAt(now)
                .build());
        messageRepository.save(AiMessage.builder()
                .conversationId(conversation.getId())
                .role(AiMessage.ROLE_ASSISTANT)
                .content(assistantReply)
                .suggestionsJson(writeSuggestions(suggestions))
                .createdAt(now)
                .build());
        return conversation;
    }

    /** Active, fresh support thread for the signed-in user, if any. */
    @Transactional
    public AssistantConversationResponse activeForSupport(Long tenantId, Long userId) {
        AiConversation conversation = conversationRepository
                .findFirstByScopeAndTenantIdAndUserIdAndStatusOrderByLastActivityAtDesc(
                        AiConversation.SCOPE_SUPPORT, tenantId, userId, AiConversation.STATUS_OPEN)
                .orElse(null);
        if (conversation == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        if (isStale(conversation, now)) {
            markClosed(conversation, AiConversation.CLOSE_INACTIVITY, now);
            return null;
        }
        return toResponse(conversation);
    }

    /** Public thread lookup by its unguessable id. Returns null when unknown. */
    @Transactional
    public AssistantConversationResponse getPublicConversation(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return null;
        }
        AiConversation conversation = conversationRepository
                .findFirstByPublicIdAndScope(publicId.trim(), AiConversation.SCOPE_PUBLIC)
                .orElse(null);
        if (conversation == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        if (AiConversation.STATUS_OPEN.equals(conversation.getStatus()) && isStale(conversation, now)) {
            markClosed(conversation, AiConversation.CLOSE_INACTIVITY, now);
        }
        return toResponse(conversation);
    }

    /**
     * Closes a thread on the user's request. Support threads only close for
     * their owner; public threads close for anyone holding the conversation id.
     */
    @Transactional
    public boolean close(String scope, String publicId, Long tenantId, Long userId) {
        if (publicId == null || publicId.isBlank()) {
            return false;
        }
        AiConversation conversation = conversationRepository
                .findFirstByPublicIdAndScope(publicId.trim(), scope).orElse(null);
        if (conversation == null) {
            return false;
        }
        if (AiConversation.SCOPE_SUPPORT.equals(scope) && !ownedBy(conversation, tenantId, userId)) {
            return false;
        }
        if (AiConversation.STATUS_OPEN.equals(conversation.getStatus())) {
            markClosed(conversation, AiConversation.CLOSE_USER, LocalDateTime.now());
        }
        return true;
    }

    @Transactional
    public int closeStaleConversations() {
        LocalDateTime now = LocalDateTime.now();
        int closed = conversationRepository.closeStale(now.minus(INACTIVITY_TIMEOUT), now);
        if (closed > 0) {
            log.info("Auto-closed {} inactive assistant conversation(s)", closed);
        }
        return closed;
    }

    private void markClosed(AiConversation conversation, String reason, LocalDateTime now) {
        conversation.setStatus(AiConversation.STATUS_CLOSED);
        conversation.setCloseReason(reason);
        conversation.setClosedAt(now);
        conversationRepository.save(conversation);
    }

    private boolean isStale(AiConversation conversation, LocalDateTime now) {
        LocalDateTime last = conversation.getLastActivityAt();
        return last == null || last.plus(INACTIVITY_TIMEOUT).isBefore(now);
    }

    private boolean ownedBy(AiConversation conversation, Long tenantId, Long userId) {
        return Objects.equals(conversation.getTenantId(), tenantId)
                && Objects.equals(conversation.getUserId(), userId);
    }

    private AssistantConversationResponse toResponse(AiConversation conversation) {
        List<AssistantMessageResponse> messages = messageRepository
                .findByConversationIdOrderByIdAsc(conversation.getId()).stream()
                .map(message -> AssistantMessageResponse.builder()
                        .id(message.getId())
                        .role(message.getRole())
                        .content(message.getContent())
                        .suggestions(readSuggestions(message.getSuggestionsJson()))
                        .createdAt(message.getCreatedAt())
                        .build())
                .toList();
        return AssistantConversationResponse.builder()
                .conversationId(conversation.getPublicId())
                .scope(conversation.getScope())
                .status(conversation.getStatus())
                .startedAt(conversation.getStartedAt())
                .lastActivityAt(conversation.getLastActivityAt())
                .messages(messages)
                .build();
    }

    private String writeSuggestions(List<AssistantSuggestion> suggestions) {
        if (suggestions == null || suggestions.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(suggestions);
        } catch (Exception ex) {
            return null;
        }
    }

    private List<AssistantSuggestion> readSuggestions(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<AssistantSuggestion>>() {});
        } catch (Exception ex) {
            return new ArrayList<>();
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replaceAll("\\s+", " ").trim();
        return cleaned.length() <= max ? cleaned : cleaned.substring(0, max);
    }
}
