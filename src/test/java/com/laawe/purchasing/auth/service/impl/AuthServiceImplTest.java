package com.laawe.purchasing.auth.service.impl;

import com.laawe.purchasing.auth.dto.request.LoginRequest;
import com.laawe.purchasing.auth.dto.request.LogoutRequest;
import com.laawe.purchasing.auth.dto.request.RefreshTokenRequest;
import com.laawe.purchasing.auth.dto.response.LoginResponse;
import com.laawe.purchasing.auth.dto.response.TokenInfo;
import com.laawe.purchasing.auth.entity.Role;
import com.laawe.purchasing.auth.entity.User;
import com.laawe.purchasing.auth.repository.UserRepository;
import com.laawe.purchasing.auth.service.JWTService;
import com.laawe.purchasing.auth.service.kafka.producer.LoggerProducerService;
import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static com.laawe.purchasing.auth.constant.AppConstant.CLAIM_MUST_CHANGE_PASSWORD;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JWTService jwtService;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private LoggerProducerService loggerProducerService;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void loginStoresSessionAndSendsAuditLog() {
        User user = activeUser();
        when(userRepository.findByIdentifier("johndoe")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123!", "encoded")).thenReturn(true);
        when(jwtService.generateToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("access-jwt", System.currentTimeMillis() + 3600000));
        when(jwtService.generateRefreshToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("refresh-jwt", System.currentTimeMillis() + 604800000));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getHeader("User-Agent")).thenReturn("JUnit");
        when(req.getHeader("X-Forwarded-For")).thenReturn("10.0.0.1");

        LoginRequest loginReq = new LoginRequest();
        loginReq.setIdentifier("johndoe");
        loginReq.setPassword("Secret123!");

        GenericApiResponse<LoginResponse> res = authService.getLogin(loginReq, req);

        assertEquals("00", res.getCode());
        assertEquals("access-jwt", res.getData().getAccessToken());
        verify(valueOperations).set(eq("ACTIVE_SESSION:JOHNDOE"), eq("refresh-jwt"), any(Duration.class));
        verify(loggerProducerService).sendMessage(any(LogRequest.class));
    }

    @Test
    void refreshTokenFailsWhenSessionRevokedOrMismatched() {
        JWTClaimsSet claims = new JWTClaimsSet.Builder().subject("johndoe").build();
        when(jwtService.validateRefreshToken("refresh-jwt")).thenReturn(claims);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("ACTIVE_SESSION:JOHNDOE")).thenReturn(null);

        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("refresh-jwt");

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.getRefreshToken(req));
        assertEquals(ResponseCode.UNAUTHORIZED, ex.getResponseCode());
    }

    @Test
    void refreshTokenRejectsInactiveUser() {
        User user = activeUser();
        user.setStatus(2);

        JWTClaimsSet claims = new JWTClaimsSet.Builder().subject("johndoe").build();
        when(jwtService.validateRefreshToken("refresh-jwt")).thenReturn(claims);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("ACTIVE_SESSION:JOHNDOE")).thenReturn("refresh-jwt");
        when(userRepository.findByUsername("johndoe")).thenReturn(Optional.of(user));

        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("refresh-jwt");

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.getRefreshToken(req));
        assertEquals(ResponseCode.USER_NOT_ACTIVE, ex.getResponseCode());
    }

    @Test
    void logoutRevokesTokensAndDeletesActiveSession() {
        HttpServletRequest httpReq = mock(HttpServletRequest.class);
        when(httpReq.getHeader("X-Forwarded-For")).thenReturn("127.0.0.1");
        when(httpReq.getHeader("User-Agent")).thenReturn("JUnit");

        LogoutRequest logoutReq = new LogoutRequest();
        logoutReq.setSecurityKey("refresh-jwt");

        when(jwtService.revokeAuthAccessToken(httpReq)).thenReturn("johndoe");
        when(jwtService.revokeAuthRefreshToken(logoutReq)).thenReturn("johndoe");

        GenericApiResponse<Object> res = authService.getLogout(logoutReq, httpReq);

        assertEquals("00", res.getCode());
        verify(redisTemplate).delete("ACTIVE_SESSION:JOHNDOE");
        verify(loggerProducerService).sendMessage(any(LogRequest.class));
    }

    @Test
    void loginAddsMustChangePasswordClaimAndFlag() {
        User user = activeUser();
        user.setMustChangePassword(true);
        when(userRepository.findByIdentifier("johndoe")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123!", "encoded")).thenReturn(true);
        when(jwtService.generateToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("access-jwt", System.currentTimeMillis() + 3600000));
        when(jwtService.generateRefreshToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("refresh-jwt", System.currentTimeMillis() + 604800000));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getHeader("User-Agent")).thenReturn("JUnit");
        when(req.getHeader("X-Forwarded-For")).thenReturn("10.0.0.1");

        LoginRequest loginReq = new LoginRequest();
        loginReq.setIdentifier("johndoe");
        loginReq.setPassword("Secret123!");

        GenericApiResponse<LoginResponse> res = authService.getLogin(loginReq, req);

        verify(jwtService).generateToken(eq("johndoe"), argThat(claims ->
                Boolean.TRUE.equals(claims.get(CLAIM_MUST_CHANGE_PASSWORD))));
        verify(jwtService).generateRefreshToken(eq("johndoe"), argThat(claims ->
                Boolean.TRUE.equals(claims.get(CLAIM_MUST_CHANGE_PASSWORD))));
        assertEquals(Boolean.TRUE, res.getData().getMustChangePassword());
    }

    @Test
    void loginWhenFlagClearedSetsFalseClaim() {
        User user = activeUser();
        user.setMustChangePassword(false);
        when(userRepository.findByIdentifier("johndoe")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123!", "encoded")).thenReturn(true);
        when(jwtService.generateToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("access-jwt", System.currentTimeMillis() + 3600000));
        when(jwtService.generateRefreshToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("refresh-jwt", System.currentTimeMillis() + 604800000));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getHeader("User-Agent")).thenReturn("JUnit");
        when(req.getHeader("X-Forwarded-For")).thenReturn("10.0.0.1");

        LoginRequest loginReq = new LoginRequest();
        loginReq.setIdentifier("johndoe");
        loginReq.setPassword("Secret123!");

        GenericApiResponse<LoginResponse> res = authService.getLogin(loginReq, req);

        verify(jwtService).generateToken(eq("johndoe"), argThat(claims ->
                claims.containsKey(CLAIM_MUST_CHANGE_PASSWORD)
                        && Boolean.FALSE.equals(claims.get(CLAIM_MUST_CHANGE_PASSWORD))));
        verify(jwtService).generateRefreshToken(eq("johndoe"), argThat(claims ->
                claims.containsKey(CLAIM_MUST_CHANGE_PASSWORD)
                        && Boolean.FALSE.equals(claims.get(CLAIM_MUST_CHANGE_PASSWORD))));
        assertEquals(Boolean.FALSE, res.getData().getMustChangePassword());
    }

    @Test
    void loginWhenFlagNullSetsFalseClaim() {
        User user = activeUser();
        user.setMustChangePassword(null);
        when(userRepository.findByIdentifier("johndoe")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123!", "encoded")).thenReturn(true);
        when(jwtService.generateToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("access-jwt", System.currentTimeMillis() + 3600000));
        when(jwtService.generateRefreshToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("refresh-jwt", System.currentTimeMillis() + 604800000));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getHeader("User-Agent")).thenReturn("JUnit");
        when(req.getHeader("X-Forwarded-For")).thenReturn("10.0.0.1");

        LoginRequest loginReq = new LoginRequest();
        loginReq.setIdentifier("johndoe");
        loginReq.setPassword("Secret123!");

        GenericApiResponse<LoginResponse> res = authService.getLogin(loginReq, req);

        verify(jwtService).generateToken(eq("johndoe"), argThat(claims ->
                claims.containsKey(CLAIM_MUST_CHANGE_PASSWORD)
                        && Boolean.FALSE.equals(claims.get(CLAIM_MUST_CHANGE_PASSWORD))));
        assertEquals(Boolean.FALSE, res.getData().getMustChangePassword());
    }

    @Test
    void refreshReflectsCurrentDatabaseFlag() {
        User user = activeUser();
        user.setMustChangePassword(true);

        JWTClaimsSet claims = new JWTClaimsSet.Builder().subject("johndoe").build();
        when(jwtService.validateRefreshToken("refresh-jwt")).thenReturn(claims);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("ACTIVE_SESSION:JOHNDOE")).thenReturn("refresh-jwt");
        when(userRepository.findByUsername("johndoe")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("new-access-jwt", System.currentTimeMillis() + 3600000));

        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("refresh-jwt");

        GenericApiResponse<LoginResponse> res = authService.getRefreshToken(req);

        verify(jwtService).generateToken(eq("johndoe"), argThat(newClaims ->
                Boolean.TRUE.equals(newClaims.get(CLAIM_MUST_CHANGE_PASSWORD))));
        assertEquals(Boolean.TRUE, res.getData().getMustChangePassword());
    }

    @Test
    void refreshClearsFlagAfterPasswordChange() {
        User user = activeUser();
        user.setMustChangePassword(false);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("johndoe")
                .claim(CLAIM_MUST_CHANGE_PASSWORD, true)
                .build();
        when(jwtService.validateRefreshToken("refresh-jwt")).thenReturn(claims);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("ACTIVE_SESSION:JOHNDOE")).thenReturn("refresh-jwt");
        when(userRepository.findByUsername("johndoe")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(eq("johndoe"), anyMap())).thenReturn(new TokenInfo("new-access-jwt", System.currentTimeMillis() + 3600000));

        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("refresh-jwt");

        GenericApiResponse<LoginResponse> res = authService.getRefreshToken(req);

        verify(jwtService).generateToken(eq("johndoe"), argThat(newClaims ->
                newClaims.containsKey(CLAIM_MUST_CHANGE_PASSWORD)
                        && Boolean.FALSE.equals(newClaims.get(CLAIM_MUST_CHANGE_PASSWORD))));
        assertEquals(Boolean.FALSE, res.getData().getMustChangePassword());
    }

    private User activeUser() {
        return User.builder()
                .id(1L)
                .idf(UUID.randomUUID())
                .username("johndoe")
                .fullName("John Doe")
                .password("encoded")
                .status(1)
                .isAdmin(false)
                .role(Role.builder().id(1L).idf(UUID.randomUUID()).name("USER").build())
                .build();
    }
}
