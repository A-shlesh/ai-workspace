package com.aiworkspace.aiworkspace.security;

import com.aiworkspace.aiworkspace.config.RateLimitProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final StringRedisTemplate redisTemplate;
    private final RateLimitProperties properties;

    public RateLimitFilter(StringRedisTemplate redisTemplate, RateLimitProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();
        String bucket;
        int limit;
        long windowSeconds;

        if (path.equals("/auth/login") || path.equals("/auth/register")) {
            bucket = "auth";
            limit = properties.getAuth().getLimit();
            windowSeconds = properties.getAuth().getWindowSeconds();
        } else if (PATH_MATCHER.match("/workspaces/*/query", path)) {
            bucket = "query";
            limit = properties.getQuery().getLimit();
            windowSeconds = properties.getQuery().getWindowSeconds();
        } else {
            filterChain.doFilter(request, response);
            return;
        }

        String identity = resolveIdentity(request);
        String key = "ratelimit:" + bucket + ":" + identity;

        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, Duration.ofSeconds(windowSeconds));
        }

        if (count != null && count > limit) {
            log.warn("Rate limit exceeded: bucket={}, identity={}, count={}", bucket, identity, count);
            response.setStatus(429);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests, please try again later.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveIdentity(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null) {
            return "user:" + auth.getName();
        }
        return "ip:" + request.getRemoteAddr();
    }
}