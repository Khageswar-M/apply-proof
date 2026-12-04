package com.applyproof.apigateway.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/v1/auth/send-otp",
            "/api/v1/auth/verify-otp",
            "/api/v1/auth/refresh",
            "/api/v1/auth/login",
            "/api/v1/auth/sign-up",
            "/api/v1/auth/register",
            "/api/v1/auth/logout"
    );
    private static final String ACCESS_COOKIE = "access_token";
    private static final String USER_ID_HEADER = "X-User-Id";

    private final WebClient webClient;

    public JwtAuthFilter(
            WebClient.Builder builder,
            @Value("${AUTH_SERVICE_URL:http://localhost:4003}") String authUrl
    ) {
        this.webClient = builder.baseUrl(authUrl).build();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (
                "OPTIONS".equalsIgnoreCase(request.getMethod().name())
                || PUBLIC_PATHS.contains(path)
                ||  path.startsWith("/api/v1/applications/health")
                || path.startsWith("/api/v1/analytics/health")
                || path.startsWith("/api/v1/auth/health")
                || path.startsWith("/api/v1/mail/health")
        ) {
            return chain.filter(exchange);
        }

        HttpCookie accessCookie = request.getCookies().getFirst(ACCESS_COOKIE);
        if (accessCookie == null || accessCookie.getValue().isBlank()) {
            return unauthorized(exchange);
        }

        return webClient.get()
                .uri("/api/v1/auth/validate")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessCookie.getValue())
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, String>>() {})
                .defaultIfEmpty(Map.of())
                .flatMap(body -> {
                    String userId = body.get("userId");
                    if (!isUserId(userId)) {
                        return unauthorized(exchange);
                    }

                    ServerHttpRequest authenticatedRequest = request.mutate()
                            .headers(headers -> {
                                headers.remove(USER_ID_HEADER);
                                headers.remove(HttpHeaders.AUTHORIZATION);
                                headers.set(USER_ID_HEADER, userId);
                            })
                            .build();
                    return chain.filter(exchange.mutate().request(authenticatedRequest).build());
                })
                .onErrorResume(WebClientResponseException.class, error -> {
                    if (error.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()
                            || error.getStatusCode().value() == HttpStatus.FORBIDDEN.value()) {
                        return unauthorized(exchange);
                    }
                    return badGateway(exchange);
                })
                .onErrorResume(WebClientRequestException.class, error -> serviceUnavailable(exchange));
    }

    private boolean isUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            return false;
        }
        try {
            UUID.fromString(userId);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    private Mono<Void> badGateway(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.BAD_GATEWAY);
        return exchange.getResponse().setComplete();
    }

    private Mono<Void> serviceUnavailable(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -1;
    }
}