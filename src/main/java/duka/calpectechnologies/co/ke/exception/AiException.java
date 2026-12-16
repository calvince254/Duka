package duka.calpectechnologies.co.ke.exception;

import org.springframework.http.HttpStatus;

/**
 * An AI subsystem failure with a stable code the clients can branch on
 * (AI_NOT_CONFIGURED, AI_UNAVAILABLE, AI_RATE_LIMITED, AI_BAD_RESPONSE).
 */
public class AiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public AiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
