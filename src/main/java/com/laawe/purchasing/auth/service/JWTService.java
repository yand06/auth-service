package com.laawe.purchasing.auth.service;

import com.laawe.purchasing.auth.dto.request.LogoutRequest;
import com.laawe.purchasing.auth.dto.response.TokenInfo;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

public interface JWTService {
    TokenInfo generateToken(String username, Map<String, Object> claims);

    TokenInfo generateRefreshToken(String username, Map<String, Object> claims);

    String revokeAuthAccessToken(HttpServletRequest serverHttpRequest);

    String revokeAuthRefreshToken(LogoutRequest logoutRequest);

    JWTClaimsSet validateAndGetClaims(String token);

    JWTClaimsSet validateRefreshToken(String token);

    boolean isTokenBlacklisted(String jti);
}
