package com.applyproof.apigateway.config.rateLimit;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component("userKeyResolver")
public class UserKeyResolver implements KeyResolver {

    private static final String USER_ID_HEADER = "X-User-Id";

    @Override
    public Mono<String> resolve(ServerWebExchange exchange) {
        return Mono.justOrEmpty(
                exchange.getRequest()
                        .getHeaders()
                        .getFirst(USER_ID_HEADER)
        )
                .filter(userId -> !userId.isBlank())
                .map(userId -> "user:" + userId);
    }
}
