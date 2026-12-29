package com.aram.legalaid.security;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class RateLimitingFilter implements Filter {

    private final ConcurrentHashMap<String, RateLimitInfo> ipRequestCounts = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    @Value("${spring.redis.enabled:false}")
    private boolean redisEnabled;

    // Limits: Max 20 requests per 1 minute per IP on auth/public AI endpoints; stricter 5/min on anonymous contact form
    private static final int MAX_REQUESTS = 20;
    private static final int MAX_CONTACT_REQUESTS = 5;
    private static final long TIME_WINDOW_MS = 60000;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String path = httpRequest.getRequestURI();

        // Dedicated stricter limit for anonymous public contact form submissions
        if (path.startsWith("/api/support/contact")) {
            String ip = getClientIP(httpRequest);
            long currentCount = incrementCounter("contact", ip);
            if (currentCount > MAX_CONTACT_REQUESTS) {
                httpResponse.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                httpResponse.setContentType("application/json");
                httpResponse.getWriter().write("{\"error\": \"Too many support inquiries submitted. Please try again after a minute.\"}");
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        // Apply rate limit strictly to authentication, OTP, password reset, and public AI endpoints
        if (path.startsWith("/api/auth/login")
                || path.startsWith("/api/auth/register")
                || path.startsWith("/api/auth/google")
                || path.startsWith("/api/auth/forgot-password")
                || path.startsWith("/api/auth/verify-reset-otp")
                || path.startsWith("/api/auth/verify-otp")
                || path.startsWith("/api/auth/reset-password")
                || path.startsWith("/api/auth/otp-verification")
                || path.startsWith("/api/public/chat")
                || path.startsWith("/api/public/speech/transcribe")) {
            String ip = getClientIP(httpRequest);
            long currentCount = incrementCounter("auth", ip);

            if (currentCount > MAX_REQUESTS) {
                httpResponse.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                httpResponse.setContentType("application/json");
                httpResponse.getWriter().write("{\"error\": \"Too many requests. Please try again after a minute.\"}");
                return;
            }
        }

        chain.doFilter(request, response);
    }

    private long incrementCounter(String bucket, String ip) {
        String key = "rl:" + bucket + ":" + ip;
        if (redisEnabled && redisTemplate != null) {
            try {
                Long count = redisTemplate.opsForValue().increment(key);
                if (count != null && count == 1L) {
                    redisTemplate.expire(key, Duration.ofMillis(TIME_WINDOW_MS));
                }
                if (count != null) {
                    return count;
                }
            } catch (Exception ignored) {
                // Graceful fallback to local counter if Redis is unreachable
            }
        }

        long now = System.currentTimeMillis();
        if (ipRequestCounts.size() > 5000) {
            ipRequestCounts.entrySet().removeIf(entry -> now - entry.getValue().windowStartTime > TIME_WINDOW_MS);
        }

        RateLimitInfo info = ipRequestCounts.compute(key, (k, v) -> {
            if (v == null || now - v.windowStartTime > TIME_WINDOW_MS) {
                return new RateLimitInfo(now, new AtomicInteger(1));
            } else {
                v.count.incrementAndGet();
                return v;
            }
        });
        return info.count.get();
    }

    private String getClientIP(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null || xfHeader.isBlank()) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0].trim();
    }

    private static class RateLimitInfo {
        final long windowStartTime;
        final AtomicInteger count;

        RateLimitInfo(long windowStartTime, AtomicInteger count) {
            this.windowStartTime = windowStartTime;
            this.count = count;
        }
    }
}
