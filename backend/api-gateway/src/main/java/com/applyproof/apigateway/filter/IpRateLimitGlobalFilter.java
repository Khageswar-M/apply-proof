package com.applyproof.apigateway.filter;

import com.applyproof.apigateway.config.rateLimit.IpKeyResolver;
import com.applyproof.apigateway.exception.RateLimitExceptionHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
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

        String path = exchange.getRequest().getURI().getPath();

        RedisRateLimiter selectedLimiter = selectLimiter(path, exchange);
        String limiterId = selectLimiterId(path, exchange);

        return ipKeyResolver.resolve(exchange)
                // Separate Redis bucket per limiter
                .map(ipKey -> limiterId + ":" + ipKey)
                .flatMap(key -> Mono.defer(() -> selectedLimiter.isAllowed(limiterId, key))
                        .map(response -> new RateLimitDecision(response, null))
                        // Redis failure: fail closed
                        .onErrorResume(error -> Mono.just(new RateLimitDecision(null, error))))
                // Could not resolve client IP: also fail closed
                .defaultIfEmpty(new RateLimitDecision(
                        null, new IllegalStateException("Client IP could not be resolved")))
                .flatMap(decision -> {

                    if (decision.error() != null) {
                        return exceptionHandler.serviceUnavailable(exchange);
                    }

                    RateLimiter.Response response = decision.response();

                    // Add rate-limit headers to both allowed and rejected responses
                    response.getHeaders().forEach(
                            (name, value) -> exchange.getResponse().getHeaders().set(name, value)
                    );

                    if (!response.isAllowed()) {
                        return exceptionHandler.tooManyRequest(exchange);
                    }

                    return chain.filter(exchange);
                });
    }

    private RedisRateLimiter selectLimiter(
            String path,
            ServerWebExchange exchange
    ){

        if(HttpMethod.OPTIONS.equals(
                exchange.getRequest().getMethod()
        )){
            return generalIpRateLimiter;
        }

        if(path.equals("/api/v1/auth/send-otp")){
            return otpSendIpRateLimiter;
        }

        if(path.equals("/api/v1/auth/verify-otp")) {
            return otpVerifyIpRateLimiter;
        }

        return generalIpRateLimiter;
    }

    private String selectLimiterId(
            String path,
            ServerWebExchange exchange
    ) {
        if(HttpMethod.OPTIONS.equals(
                exchange.getRequest().getMethod()
        )) {
            return "global-ip";
        }

        if(path.equals("/api/v1/auth/send-otp")) {
            return "otp-send-ip";
        }

        if(path.equals("/api/v1/auth/verify-otp")) {
            return "otp-verify-ip";
        }

        return "global-ip";
    }

    private record RateLimitDecision(
            RateLimiter.Response response,
            Throwable error
    ){}

    @Override
    public int getOrder() {

        // Execute before JwtAuthFilter (-1)
        return -2;
    }
}
