package com.applyproof.apigateway.filter;

import com.applyproof.apigateway.config.rateLimit.UserKeyResolver;
import com.applyproof.apigateway.exception.RateLimitExceptionHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;

public class UserRateLimitGlobalFilter {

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
}
