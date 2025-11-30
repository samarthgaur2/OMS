package com.ecommerce.inventory.filter;

import com.ecommerce.inventory.config.RateLimitConfig;
import com.ecommerce.inventory.exception.RateLimitExceededException;
import io.github.bucket4j.Bucket;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Order(1)
@RequiredArgsConstructor
@Slf4j
public class RateLimitFilter implements Filter {

    private final RateLimitConfig rateLimitConfig;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        
        // Skip rate limiting for actuator endpoints
        String requestPath = httpRequest.getRequestURI();
        if (requestPath.startsWith("/actuator") || requestPath.startsWith("/swagger") || 
            requestPath.startsWith("/api-docs") || requestPath.startsWith("/v3/api-docs")) {
            chain.doFilter(request, response);
            return;
        }
        
        String clientKey = getClientKey(httpRequest);
        String endpoint = requestPath + ":" + httpRequest.getMethod();
        
        Bucket bucket = rateLimitConfig.resolveBucket(clientKey, endpoint);
        
        if (bucket.tryConsume(1)) {
            chain.doFilter(request, response);
        } else {
            log.warn("Rate limit exceeded for client: {}, endpoint: {}", clientKey, endpoint);
            throw new RateLimitExceededException("Rate limit exceeded. Please try again later.");
        }
    }

    private String getClientKey(HttpServletRequest request) {
        // Use IP address as the key for rate limiting
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

