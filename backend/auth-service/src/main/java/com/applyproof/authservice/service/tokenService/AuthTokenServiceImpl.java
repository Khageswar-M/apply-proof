package com.applyproof.authservice.service.tokenService;

import com.applyproof.authservice.dto.response.TokenPair;
import com.applyproof.authservice.exception.InvalidTokenException;
import com.applyproof.authservice.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthTokenServiceImpl implements AuthTokenService {

    private final JwtUtil jwtUtil;

    public AuthTokenServiceImpl(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public TokenPair issue(String email, String userId) {
        return new TokenPair(
                jwtUtil.generateAccessToken(email, userId),
                jwtUtil.generateRefreshToken(email, userId));
    }

    @Override
    public TokenPair refresh(String refreshToken) {
        Claims claims;
        try {
            claims = jwtUtil.parse(refreshToken);      // checks signature + expiry
        } catch (JwtException e) {
            throw new InvalidTokenException("Invalid or expired refresh token");
        }

        if (!"refresh".equals(claims.get("type", String.class))) {
            throw new InvalidTokenException("Not a refresh token");
        }

        String userId = claims.get("userId", String.class);
        if (userId == null || userId.isBlank()) {
            throw new InvalidTokenException("Refresh token has no user identity");
        }
        try {
            UUID.fromString(userId);
        } catch (IllegalArgumentException exception) {
            throw new InvalidTokenException("Refresh token has an invalid user identity");
        }

        return issue(claims.getSubject(), userId);
    }
}
