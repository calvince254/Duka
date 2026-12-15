package duka.calpectechnologies.co.ke.dto;

/**
 * Public details of the session that blocked a sign-in. Clients use this to
 * tell "another device/browser" apart from "this same client re-signing in".
 */
public record ActiveSessionInfo(
        boolean sameClient,
        String device,
        String location,
        Long startedAt,
        Long lastActiveAt
) {}
