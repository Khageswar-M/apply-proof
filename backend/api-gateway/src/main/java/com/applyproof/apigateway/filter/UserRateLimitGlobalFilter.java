package com.applyproof.apigateway.filter;

import com.applyproof.apigateway.config.rateLimit.UserKeyResolver;
import com.applyproof.apigateway.exception.RateLimitExceptionHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.core.Ordered;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

public class UserRateLimitGlobalFilter implements GlobalFilter, Ordered {

    private final UserKeyResolver userKeyResolver;

    private final RedisRateLimiter applicationUserRateLimiter;

    private final RedisRateLimiter analyticsUserRateLimiter;

    private final RedisRateLimiter mailUserRateLimiter;

    private final RateLimitExceptionHandler exceptionHandler;

    public UserRateLimitGlobalFilter(
            UserKeyResolver userKeyResolver,

            @Qualifier("applicationUserRateLimiter")
            RedisRateLimiter applicationUserRateLimiter,

            @Qualifier("analyticsUserRateLimiter")
            RedisRateLimiter analyticsUserRateLimiter,

            @Qualifier("mailUserRateLimiter")
            RedisRateLimiter mailUserRateLimiter,

            RateLimitExceptionHandler exceptionHandler
    ) {
        this.userKeyResolver = userKeyResolver;

        this.applicationUserRateLimiter = applicationUserRateLimiter;

        this.analyticsUserRateLimiter = analyticsUserRateLimiter;

        this.mailUserRateLimiter = mailUserRateLimiter;

        this.exceptionHandler = exceptionHandler;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return null;
    }

    private RedisRateLimiter selectTimer(String path) {
        if(path.startsWith("/api/v1/applications")) {
            return applicationUserRateLimiter;
        }

        if(path.startsWith("/api/v1/analytics")) {
            return analyticsUserRateLimiter;
        }

        if(path.startsWith("/api/v1/mail")) {
            return mailUserRateLimiter;
        }

        return null;
    }

    private String selectTimerId(String path) {
        if(path.startsWith("/api/v1/applications")) {
            return "application-user";
        }

        if(path.startsWith("/api/v1/analytics")) {
            return "analytics-user";
        }

        if(path.startsWith("/api/v1/mail")) {
            return "mail-user";
        }

        return "unknown";
    }

    private void RateLimitDecision(
            RateLimiter.Response response,
            Throwable error
    ) {}

    @Override
    public int getOrder() {

        // Execute after JwtAuthFilter (-1)
        return 0;
    }
}
