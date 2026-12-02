package com.applyproof.unit.authService;

import com.applyproof.authservice.dto.response.TokenPair;
import com.applyproof.authservice.exception.InvalidTokenException;
import com.applyproof.authservice.service.tokenService.AuthTokenServiceImpl;
import com.applyproof.authservice.utils.JwtUtil;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthTokenServiceImplTest {

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private Claims claims;

    @InjectMocks
    private AuthTokenServiceImpl authTokenService;

    private final String email = "test@example.com";
    private final String userId = UUID.randomUUID().toString();

    // ==================================================
    // 1. issue() TESTS
    // ==================================================

    @Test
    void issue_shouldGenerateAccessAndRefreshTokens() {

        String accessToken = "generated-access-token";
        String refreshToken = "generated-refresh-token";

        when(jwtUtil.generateAccessToken(email, userId))
                .thenReturn(accessToken);

        when(jwtUtil.generateRefreshToken(email, userId))
                .thenReturn(refreshToken);

        TokenPair result = authTokenService.issue(email, userId);

        assertNotNull(result);
        assertEquals(accessToken, result.accessToken());
        assertEquals(refreshToken, result.refreshToken());

        verify(jwtUtil).generateAccessToken(email, userId);
        verify(jwtUtil).generateRefreshToken(email, userId);
    }

    // ==================================================
    // 2. refresh() TESTS
    // ==================================================

    @Test
    void refresh_shouldGenerateNewTokenPairForValidRefreshToken() {

        String refreshToken = "valid-refresh-token";

        when(jwtUtil.parse(refreshToken)).thenReturn(claims);

        when(claims.get("type", String.class))
                .thenReturn("refresh");

        when(claims.get("userId", String.class))
                .thenReturn(userId);

        when(claims.getSubject())
                .thenReturn(email);

        when(jwtUtil.generateAccessToken(email, userId))
                .thenReturn("new-access-token");

        when(jwtUtil.generateRefreshToken(email, userId))
                .thenReturn("new-refresh-token");

        TokenPair result = authTokenService.refresh(refreshToken);

        assertNotNull(result);
        assertEquals("new-access-token", result.accessToken());
        assertEquals("new-refresh-token", result.refreshToken());

        verify(jwtUtil).parse(refreshToken);
        verify(jwtUtil).generateAccessToken(email, userId);
        verify(jwtUtil).generateRefreshToken(email, userId);
    }

    @Test
    void refresh_shouldThrowExceptionWhenJwtIsInvalidOrExpired() {

        String refreshToken = "invalid-refresh-token";

        when(jwtUtil.parse(refreshToken))
                .thenThrow(new JwtException("Invalid JWT"));

        assertThrows(
                InvalidTokenException.class,
                () -> authTokenService.refresh(refreshToken)
        );

        verify(jwtUtil).parse(refreshToken);

        verify(jwtUtil, never()).generateAccessToken(anyString(), anyString());
        verify(jwtUtil, never()).generateRefreshToken(anyString(), anyString());
    }

    @Test
    void refresh_shouldRejectAccessToken() {

        String accessToken = "valid-access-token";

        when(jwtUtil.parse(accessToken)).thenReturn(claims);

        when(claims.get("type", String.class))
                .thenReturn("access");

        assertThrows(
                InvalidTokenException.class,
                () -> authTokenService.refresh(accessToken)
        );

        verify(jwtUtil).parse(accessToken);

        verify(jwtUtil, never()).generateAccessToken(anyString(), anyString());
        verify(jwtUtil, never()).generateRefreshToken(anyString(), anyString());
    }

    @Test
    void refresh_shouldRejectNullUserId() {

        String refreshToken = "refresh-token";

        when(jwtUtil.parse(refreshToken)).thenReturn(claims);

        when(claims.get("type", String.class))
                .thenReturn("refresh");

        when(claims.get("userId", String.class))
                .thenReturn(null);

        assertThrows(
                InvalidTokenException.class,
                () -> authTokenService.refresh(refreshToken)
        );

        verify(jwtUtil, never()).generateAccessToken(anyString(), anyString());
        verify(jwtUtil, never()).generateRefreshToken(anyString(), anyString());
    }

    @Test
    void refresh_shouldRejectBlankUserId() {

        String refreshToken = "refresh-token";

        when(jwtUtil.parse(refreshToken)).thenReturn(claims);

        when(claims.get("type", String.class))
                .thenReturn("refresh");

        when(claims.get("userId", String.class))
                .thenReturn("   ");

        assertThrows(
                InvalidTokenException.class,
                () -> authTokenService.refresh(refreshToken)
        );

        verify(jwtUtil, never()).generateAccessToken(anyString(), anyString());
        verify(jwtUtil, never()).generateRefreshToken(anyString(), anyString());
    }

    @Test
    void refresh_shouldRejectInvalidUserIdFormat() {

        String refreshToken = "refresh-token";

        when(jwtUtil.parse(refreshToken)).thenReturn(claims);

        when(claims.get("type", String.class))
                .thenReturn("refresh");

        when(claims.get("userId", String.class))
                .thenReturn("invalid-uuid");

        assertThrows(
                InvalidTokenException.class,
                () -> authTokenService.refresh(refreshToken)
        );

        verify(jwtUtil, never()).generateAccessToken(anyString(), anyString());
        verify(jwtUtil, never()).generateRefreshToken(anyString(), anyString());
    }
}