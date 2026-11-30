package com.applyproof.apigateway.filter;

import com.applyproof.apigateway.config.rateLimit.IpKeyResolver;
import com.applyproof.apigateway.exception.RateLimitExceptionHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class IpRateLimitGlobalFilter implements GlobalFilter, Ordered {

    private final IpKeyResolver ipKeyResolver;

    private final RedisRateLimiter generalIpRateLimiter;

    private final RedisRateLimiter otpSendIpRateLimiter;

    private final RedisRateLimiter otpVerifyIpRateLimiter;

    private final RateLimitExceptionHandler exceptionHandler;

    public IpRateLimitGlobalFilter(
            IpKeyResolver ipKeyResolver,

            @Qualifier("generalIpRateLimiter")
            RedisRateLimiter generalIpRateLimiter,

            @Qualifier("otpSendIpRateLimiter")
            RedisRateLimiter otpSendIpRateLimiter,

            @Qualifier("otpVerifyIpRateLimiter")
            RedisRateLimiter otpVerifyIpRateLimiter,

            RateLimitExceptionHandler exceptionHandler
    ){
        this.ipKeyResolver = ipKeyResolver;
        this.generalIpRateLimiter = generalIpRateLimiter;
        this.otpSendIpRateLimiter = otpSendIpRateLimiter;
        this.otpVerifyIpRateLimiter = otpVerifyIpRateLimiter;
        this.exceptionHandler = exceptionHandler;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return null;
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
