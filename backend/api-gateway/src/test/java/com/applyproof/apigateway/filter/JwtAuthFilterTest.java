package com.applyproof.apigateway.filter;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtAuthFilterTest {

    private static final String USER_ID = "f31f4847-e6e3-48be-8d0d-b18a07993243";

    @Test
    void protectedRequestsWithoutAccessCookieAreRejected() {
        JwtAuthFilter filter = new JwtAuthFilter(WebClient.builder(), "http://localhost:4003");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/applications").build());
        AtomicReference<Boolean> downstreamCalled = new AtomicReference<>(false);
        GatewayFilterChain chain = ignored -> {
            downstreamCalled.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertFalse(downstreamCalled.get());
    }

    @Test
    void refreshEndpointPassesThroughForAuthServiceValidation() {
        JwtAuthFilter filter = new JwtAuthFilter(WebClient.builder(), "http://localhost:4003");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/refresh")
                        .cookie(new HttpCookie("refresh_token", "refresh-token"))
                        .build());
        AtomicReference<Boolean> downstreamCalled = new AtomicReference<>(false);
        GatewayFilterChain chain = ignored -> {
            downstreamCalled.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertTrue(downstreamCalled.get());
    }

    @Test
    void rejectedAccessTokenDoesNotReachDownstream() throws IOException {
        HttpServer authServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        authServer.createContext("/api/v1/auth/validate", request -> {
            request.sendResponseHeaders(401, -1);
            request.close();
        });
        authServer.start();

        try {
            JwtAuthFilter filter = new JwtAuthFilter(
                    WebClient.builder(),
                    "http://127.0.0.1:" + authServer.getAddress().getPort());
            MockServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.get("/api/v1/applications")
                            .cookie(new HttpCookie("access_token", "expired-access-token"))
                            .build());
            AtomicReference<Boolean> downstreamCalled = new AtomicReference<>(false);
            GatewayFilterChain chain = ignored -> {
                downstreamCalled.set(true);
                return Mono.empty();
            };

            filter.filter(exchange, chain).block();

            assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
            assertFalse(downstreamCalled.get());
        } finally {
            authServer.stop(0);
        }
    }

    @Test
    void validAccessCookieSetsVerifiedIdentityAndRemovesClientIdentityHeaders() throws IOException {
        HttpServer authServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<String> authorizationHeader = new AtomicReference<>();
        authServer.createContext("/api/v1/auth/validate", request -> {
            authorizationHeader.set(request.getRequestHeaders().getFirst("Authorization"));
            byte[] body = ("{\"userId\":\"" + USER_ID + "\"}").getBytes(StandardCharsets.UTF_8);
            request.getResponseHeaders().set("Content-Type", "application/json");
            request.sendResponseHeaders(200, body.length);
            try (var responseBody = request.getResponseBody()) {
                responseBody.write(body);
            }
        });
        authServer.start();

        try {
            JwtAuthFilter filter = new JwtAuthFilter(
                    WebClient.builder(),
                    "http://127.0.0.1:" + authServer.getAddress().getPort());
            MockServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.get("/api/v1/applications")
                            .cookie(new HttpCookie("access_token", "signed-access-token"))
                            .header("X-User-Id", "client-controlled-id")
                            .header("Authorization", "Bearer client-controlled-token")
                            .build());
            AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
            GatewayFilterChain chain = forwarded -> {
                forwardedExchange.set(forwarded);
                return Mono.empty();
            };

            filter.filter(exchange, chain).block();

            assertEquals("Bearer signed-access-token", authorizationHeader.get());
            assertEquals(USER_ID, forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Id"));
            assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("Authorization"));
        } finally {
            authServer.stop(0);
        }
    }
}
