package com.aram.legalaid.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Issues short-lived, single-use WebSocket handshake tickets so long-lived
 * JWT access tokens never appear in WebSocket query strings or HTTP access logs.
 * Uses Redis for horizontal multi-replica scaling when spring.redis.enabled=true,
 * falling back cleanly to local memory in single-node or dev environments.
 */
@Service
public class WebSocketTicketService {

    private static final long TICKET_TTL_SECONDS = 30L;
    private static final String REDIS_KEY_PREFIX = "ws:ticket:";
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, TicketEntry> tickets = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    @Value("${spring.redis.enabled:false}")
    private boolean redisEnabled;

    public record TicketEntry(String email, int tokenVersion, Instant expiresAt) {}

    public String issueTicket(String email, int tokenVersion) {
        cleanupExpired();
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        if (redisEnabled && redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(
                        REDIS_KEY_PREFIX + ticket,
                        email + "|" + tokenVersion,
                        Duration.ofSeconds(TICKET_TTL_SECONDS)
                );
                return ticket;
            } catch (Exception ignored) {
                // Fall back to in-memory ticket store if Redis is momentarily unavailable
            }
        }

        tickets.put(ticket, new TicketEntry(email, tokenVersion, Instant.now().plusSeconds(TICKET_TTL_SECONDS)));
        return ticket;
    }

    public TicketEntry consumeTicket(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            return null;
        }
        String trimmed = ticket.trim();

        if (redisEnabled && redisTemplate != null) {
            try {
                String payload = redisTemplate.opsForValue().getAndDelete(REDIS_KEY_PREFIX + trimmed);
                if (payload != null) {
                    int sep = payload.lastIndexOf('|');
                    if (sep > 0) {
                        String email = payload.substring(0, sep);
                        int tv = Integer.parseInt(payload.substring(sep + 1));
                        return new TicketEntry(email, tv, Instant.now().plusSeconds(TICKET_TTL_SECONDS));
                    }
                }
            } catch (Exception ignored) {
                // Fall back to checking local map
            }
        }

        TicketEntry entry = tickets.remove(trimmed);
        if (entry == null || Instant.now().isAfter(entry.expiresAt())) {
            return null;
        }
        return entry;
    }

    private void cleanupExpired() {
        Instant now = Instant.now();
        tickets.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt()));
    }
}
