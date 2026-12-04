package com.applyproof.authservice.service.tokenService;

import com.applyproof.authservice.dto.response.TokenPair;

public interface AuthTokenService {
    TokenPair issue(String email, String userId);
    TokenPair refresh(String refreshToken);
}
