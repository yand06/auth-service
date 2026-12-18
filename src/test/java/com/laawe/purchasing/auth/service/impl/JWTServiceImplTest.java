package com.laawe.purchasing.auth.service.impl;

import com.laawe.purchasing.auth.config.JwtConfig;
import com.laawe.purchasing.auth.dto.request.LogoutRequest;
import com.laawe.purchasing.auth.dto.response.TokenInfo;
import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.exception.BusinessException;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JWTServiceImplTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private JWTServiceImpl jwtService;

    @BeforeEach
    void setUp() {
        JwtConfig config = new JwtConfig();
        config.setSecret("0123456789abcdef0123456789abcdef0123456789abcdef");
        config.setExpiration(3600000L);
        config.setRefreshExpiration(604800000L);
        config.setIssuer("http://localhost:8081");

        jwtService = new JWTServiceImpl(config, redisTemplate);
        jwtService.init();
    }

    @Test
    void generateAndValidateAccessToken() throws Exception {
        when(redisTemplate.hasKey(anyString())).thenReturn(false);

        TokenInfo token = jwtService.generateToken("johndoe", Map.of(
                "user_id", "user-123",
                "roles", "ADMIN"
        ));

        JWTClaimsSet claims = jwtService.validateAndGetClaims(token.token());
        assertEquals("johndoe", claims.getSubject());
        assertEquals("johndoe", claims.getStringClaim("username"));
        assertEquals("access", claims.getStringClaim("token_type"));
        assertEquals("user-123", claims.getStringClaim("user_id"));
        assertEquals("ADMIN", claims.getStringClaim("roles"));
    }

    @Test
    void validateRefreshTokenRejectsAccessToken() {
        when(redisTemplate.hasKey(anyString())).thenReturn(false);
        TokenInfo accessToken = jwtService.generateToken("johndoe", Map.of("user_id", "u1", "roles", "USER"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> jwtService.validateRefreshToken(accessToken.token()));
        assertEquals(ResponseCode.UNAUTHORIZED, ex.getResponseCode());
    }

    @Test
    void validateRejectsInvalidAndBlacklistedTokensWithUnauthorized() {
        BusinessException invalidEx = assertThrows(BusinessException.class,
                () -> jwtService.validateAndGetClaims("not-a-jwt"));
        assertEquals(ResponseCode.UNAUTHORIZED, invalidEx.getResponseCode());

        TokenInfo token = jwtService.generateToken("johndoe", Map.of("user_id", "u1", "roles", "USER"));
        when(redisTemplate.hasKey(startsWith("BLACKLIST:"))).thenReturn(true);

        BusinessException blacklistedEx = assertThrows(BusinessException.class,
                () -> jwtService.validateAndGetClaims(token.token()));
        assertEquals(ResponseCode.UNAUTHORIZED, blacklistedEx.getResponseCode());
    }

    @Test
    void refreshTokenCopiesMustChangePasswordClaimWhenPresent() throws Exception {
        when(redisTemplate.hasKey(anyString())).thenReturn(false);

        TokenInfo refresh = jwtService.generateRefreshToken("johndoe", Map.of(
                "user_id", "u1",
                "must_change_password", true
        ));

        JWTClaimsSet claims = jwtService.validateRefreshToken(refresh.token());
        assertEquals(Boolean.TRUE, claims.getBooleanClaim("must_change_password"));
    }

    @Test
    void refreshTokenOmitsMustChangePasswordClaimWhenAbsent() throws Exception {
        when(redisTemplate.hasKey(anyString())).thenReturn(false);

        TokenInfo refresh = jwtService.generateRefreshToken("johndoe", Map.of("user_id", "u1"));

        JWTClaimsSet claims = jwtService.validateRefreshToken(refresh.token());
        assertNull(claims.getClaim("must_change_password"));
    }

    @Test
    void revokeTokensWritesToRedisWithTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        TokenInfo access = jwtService.generateToken("johndoe", Map.of("user_id", "u1"));
        TokenInfo refresh = jwtService.generateRefreshToken("johndoe", Map.of("user_id", "u1"));

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getHeader("Authorization")).thenReturn("Bearer " + access.token());

        LogoutRequest logoutReq = new LogoutRequest();
        logoutReq.setSecurityKey(refresh.token());

        assertEquals("johndoe", jwtService.revokeAuthAccessToken(req));
        assertEquals("johndoe", jwtService.revokeAuthRefreshToken(logoutReq));

        verify(valueOperations, times(2)).set(startsWith("BLACKLIST:"), eq(""), any(Duration.class));
    }
}
