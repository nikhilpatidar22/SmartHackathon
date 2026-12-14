package com.smarthackathon.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smarthackathon.dto.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Simple per-IP fixed-window rate limiter.
 *
 * This protects a single instance. In a multi-replica deployment, limits
 * should also be enforced at the reverse proxy/API gateway level (or with a
 * shared store such as Redis). The auth service has its own limiter.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final AtomicLong REQUEST_COUNTER = new AtomicLong();

    private final ObjectMapper objectMapper;
    private final int maxRequests;
    private final long windowMillis;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(
            ObjectMapper objectMapper,
            @Value("${app.rate-limit.max-requests:300}") int maxRequests,
            @Value("${app.rate-limit.window-seconds:900}") long windowSeconds) {
        this.objectMapper = objectMapper;
        this.maxRequests = maxRequests;
        this.windowMillis = windowSeconds * 1000L;
    }

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return true;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String clientKey = request.getRemoteAddr();
        long now = System.currentTimeMillis();

        Window window = windows.compute(clientKey, (key, existing) -> {
            if (existing == null || now - existing.windowStart >= windowMillis) {
                return new Window(now);
            }
            existing.count++;
            return existing;
        });

        // Opportunistic cleanup to keep the map bounded by recent clients.
        if (REQUEST_COUNTER.incrementAndGet() % 1000 == 0) {
            removeExpiredWindows(now);
        }

        if (window.count > maxRequests) {
            long retryAfterSeconds = Math.max(
                    1,
                    (window.windowStart + windowMillis - now) / 1000);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(
                    response.getOutputStream(),
                    ApiResponse.error(
                            "Too many requests. Please try again later.",
                            "RATE_LIMITED",
                            "Request limit exceeded for this IP address"));
            return;
        }

        response.setHeader("RateLimit-Limit", String.valueOf(maxRequests));
        filterChain.doFilter(request, response);
    }

    private void removeExpiredWindows(long now) {
        Iterator<Map.Entry<String, Window>> iterator = windows.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Window> entry = iterator.next();
            if (now - entry.getValue().windowStart >= windowMillis * 2) {
                windows.remove(entry.getKey());
            }
        }
    }

    private static final class Window {
        private final long windowStart;
        private int count = 1;

        private Window(long windowStart) {
            this.windowStart = windowStart;
        }
    }
}
