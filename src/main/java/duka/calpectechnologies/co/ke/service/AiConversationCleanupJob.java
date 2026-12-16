package duka.calpectechnologies.co.ke.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Closes assistant conversations that have been idle for 10 minutes. */
@Component
@RequiredArgsConstructor
@Slf4j
public class AiConversationCleanupJob {

    private final AiConversationService conversationService;

    @Scheduled(fixedDelay = 60_000L, initialDelay = 30_000L)
    public void closeInactiveConversations() {
        try {
            conversationService.closeStaleConversations();
        } catch (Exception ex) {
            log.warn("Assistant conversation cleanup failed: {}", ex.getMessage());
        }
    }
}
