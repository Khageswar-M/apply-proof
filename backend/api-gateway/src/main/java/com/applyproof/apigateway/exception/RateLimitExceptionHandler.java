package com.applyproof.apigateway.exception;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Component
public class RateLimitExceptionHandler {

    /*
     * HTTP 429 - Too Many Requests
     * HTTP 503 - Redis unavailable
     * HTTP 401 - Missing authenticated user identity
     */

    public Mono<Void> tooManyRequest(ServerWebExchange exchange) {
        return writeResponse(
                exchange,
                HttpStatus.TOO_MANY_REQUESTS,
                "Too many requests. Please try again later."
        );
    }

    public Mono<Void> serviceUnavailable(ServerWebExchange exchange) {
        return writeResponse(
                exchange,
                HttpStatus.SERVICE_UNAVAILABLE,
                "Request protection service is temporarily unavailable."
        );
    }

    public Mono<Void> unauthorized(ServerWebExchange exchange) {
        return writeResponse(
                exchange,
                HttpStatus.UNAUTHORIZED,
                "Authentication is required."
        );
    }

    private Mono<Void> writeResponse(
            ServerWebExchange exchange,
            HttpStatus status,
            String message
    ) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.empty();
        }

        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().setCacheControl("no-store");

        String responseBody = """
                {
                  "success": false,
                  "message": "%s",
                  "data": null,
                  "timestamp": "%s"
                }
                """.formatted(message, Instant.now());

        byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);

        DataBuffer buffer = exchange.getResponse()
                .bufferFactory()
                .wrap(bytes);

        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}