package com.applyproof.apigateway.config.rateLimit;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;


@Component("ipKeyResolver")
@Primary
public class IpKeyResolver implements KeyResolver {

    /*
    * Responsibility: Generate a unique Redis rate-limit key for each client IP.
    *
    * Example:
    *   ip:192.168.1.10
    *   ip:192.168.1.11
    *   ip:192.168.1.12
    *
    * Note: This resolver deliberately doesn't trust client-supplied forwarding headers.
    * */
    @Override
    public Mono<String> resolve(ServerWebExchange exchange) {
        return Mono.justOrEmpty(
                exchange.getRequest().getRemoteAddress()
        ).map(address -> address.getAddress().getHostAddress())
                .filter(ip -> !ip.isBlank())
                .map(ip -> "ip:" + ip);
    }

}
