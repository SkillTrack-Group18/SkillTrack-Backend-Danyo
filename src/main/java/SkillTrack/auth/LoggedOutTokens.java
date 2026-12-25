package SkillTrack.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Remembers tokens that were logged out, until they would have expired anyway (at most 1 hour).
 * Kept in memory: it is empty after a restart, and is not shared if the app runs on several servers.
 */
@Component
@Profile("!dev")
public class LoggedOutTokens {

    private final Map<String, Instant> expiryByTokenId = new ConcurrentHashMap<>();

    public void add(Jwt token) {
        Instant now = Instant.now();
        // One extra minute: expiry is checked with 60 seconds of tolerance for clock differences.
        expiryByTokenId.values().removeIf(expiry -> expiry.plusSeconds(60).isBefore(now));
        expiryByTokenId.put(token.getId(), token.getExpiresAt());
    }

    public boolean contains(Jwt token) {
        return expiryByTokenId.containsKey(token.getId());
    }
}
