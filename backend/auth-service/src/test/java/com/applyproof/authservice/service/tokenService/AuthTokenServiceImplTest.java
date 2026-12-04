package com.applyproof.authservice.service.tokenService;

import com.applyproof.authservice.dto.response.TokenPair;
import com.applyproof.authservice.exception.InvalidTokenException;
import com.applyproof.authservice.utils.JwtUtil;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthTokenServiceImplTest {

    private static final String USER_ID = "f31f4847-e6e3-48be-8d0d-b18a07993243";

    @Test
    void refreshTokenPreservesIdentityAndAccessTokensCannotBeUsedForRefresh() {
        JwtUtil jwtUtil = new JwtUtil(
                Base64.getEncoder().encodeToString(new byte[32]),
                60_000,
                604_800_000);
        AuthTokenServiceImpl tokenService = new AuthTokenServiceImpl(jwtUtil);

        TokenPair initialTokens = tokenService.issue("user@example.com", USER_ID);
        TokenPair refreshedTokens = tokenService.refresh(initialTokens.refreshToken());

        assertTrue(jwtUtil.isAccessToken(refreshedTokens.accessToken()));
        assertTrue(jwtUtil.isRefreshToken(refreshedTokens.refreshToken()));
        assertEquals(USER_ID, jwtUtil.extractUserId(refreshedTokens.accessToken()));
        assertEquals(USER_ID, jwtUtil.extractUserId(refreshedTokens.refreshToken()));
        assertFalse(jwtUtil.isAccessToken(initialTokens.refreshToken()));
        assertThrows(InvalidTokenException.class, () -> tokenService.refresh(initialTokens.accessToken()));
    }
}
