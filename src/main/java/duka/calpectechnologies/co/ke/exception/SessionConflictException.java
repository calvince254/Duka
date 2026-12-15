package duka.calpectechnologies.co.ke.exception;

import duka.calpectechnologies.co.ke.dto.ActiveSessionInfo;
import lombok.Getter;

/**
 * The account already has an active session on another device/browser or on
 * the same client. The client can retry with forceLogin=true to end it.
 */
@Getter
public class SessionConflictException extends RuntimeException {

    private final String code = "SESSION_ACTIVE";
    private final ActiveSessionInfo session;

    public SessionConflictException(String message, ActiveSessionInfo session) {
        super(message);
        this.session = session;
    }
}
