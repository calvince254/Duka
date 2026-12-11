package duka.calpectechnologies.co.ke.exception;

import lombok.Getter;

/**
 * The account already has an active session on another device/browser.
 * The client can retry the login with forceLogin=true to end it.
 */
@Getter
public class SessionConflictException extends RuntimeException {

    private final String code = "SESSION_ACTIVE";

    public SessionConflictException(String message) {
        super(message);
    }
}