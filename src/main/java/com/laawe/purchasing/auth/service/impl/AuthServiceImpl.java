package com.laawe.purchasing.auth.service.impl;

import com.laawe.purchasing.auth.dto.request.LoginRequest;
import com.laawe.purchasing.auth.dto.request.LogoutRequest;
import com.laawe.purchasing.auth.dto.request.RefreshTokenRequest;
import com.laawe.purchasing.auth.dto.response.LoginResponse;
import com.laawe.purchasing.auth.dto.response.TokenInfo;
import com.laawe.purchasing.auth.entity.User;
import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.i18n.Translator;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.auth.repository.UserRepository;
import com.laawe.purchasing.auth.service.AuthService;
import com.laawe.purchasing.auth.service.JWTService;
import com.laawe.purchasing.auth.service.kafka.producer.LoggerProducerService;
import com.laawe.purchasing.auth.util.LogRequestBuilderHelper;
import com.laawe.purchasing.auth.util.TimeHelper;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static com.laawe.purchasing.auth.constant.AppConstant.*;

@Slf4j
@RequiredArgsConstructor
@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JWTService jwtService;
    private final RedisTemplate<String, String> redisTemplate;
    private final LoggerProducerService loggerProducerService;

    @Override
    public GenericApiResponse<LoginResponse> getLogin(LoginRequest loginRequest, HttpServletRequest httpServletRequest) {

        log.info("RECEIVE REQUEST LOGIN FOR IDENTIFIER {}", loginRequest.getIdentifier());

        User user = userRepository.findByIdentifier(loginRequest.getIdentifier())
                .orElseThrow(() -> new BusinessException(ResponseCode.INVALID_IDENTIFIER, Translator.toLocale(ResponseCode.INVALID_IDENTIFIER.getMessageKey())));

        if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            throw new BusinessException(ResponseCode.INVALID_PASSWORD, Translator.toLocale(ResponseCode.INVALID_PASSWORD.getMessageKey()));
        }

        if (user.getStatus() == 2) {
            throw new BusinessException(ResponseCode.USER_NOT_ACTIVE, Translator.toLocale(ResponseCode.USER_NOT_ACTIVE.getMessageKey()));
        } else if (user.getStatus() == 3) {
            throw new BusinessException(ResponseCode.USER_DELETED, Translator.toLocale(ResponseCode.USER_DELETED.getMessageKey()));
        }

        String roleName = user.getRole().getName();
        Map<String, Object> claims = Map.of(
                "user_id", user.getIdf().toString(),
                "roles", roleName
        );

        TokenInfo token = jwtService.generateToken(user.getUsername(), claims);
        TokenInfo refreshToken = jwtService.generateRefreshToken(user.getUsername(), claims);
        Instant userExpiresIn = TimeHelper.toInstant(token.expiresTime());
        Instant refreshTokenExpiresIn = TimeHelper.toInstant(refreshToken.expiresTime());

        LoginResponse data = new LoginResponse()
                .setUserIdf(user.getIdf())
                .setUserName(user.getUsername())
                .setUserFullName(user.getFullName())
                .setUserRole(user.getRole().getName())
                .setAccessToken(token.token())
                .setUserAccessExpiresIn(userExpiresIn)
                .setRefreshToken(refreshToken.token())
                .setRefreshExpiresIn(refreshTokenExpiresIn);

        redisTemplate.opsForValue().set(
                "ACTIVE_SESSION:" + user.getUsername().toUpperCase(),
                refreshToken.token(),
                Duration.ofMillis(SEVEN_DAYS_IN_MILLISECONDS)
        );


        log.info("SUCCESS LOGIN FOR IDENTIFIER {}", loginRequest.getIdentifier());

        String userAgent = httpServletRequest.getHeader(USER_AGENT);
        String userIpAddress = httpServletRequest.getHeader(X_FORWARDER_FOR);

        if (userIpAddress == null || userIpAddress.isEmpty() || UNKNOWN.equalsIgnoreCase(userIpAddress)) {
            // Jika tidak ada header X-Forwarded-For, ambil IP secara langsung
            userIpAddress = httpServletRequest.getRemoteAddr();
        } else {
            userIpAddress = userIpAddress.split(",")[0].trim();
        }

        LogRequest log = LogRequestBuilderHelper.buildAuthActivityLog(
                "USER_LOGIN_SUCCESS",
                user.getUsername(),
                userIpAddress,
                userAgent,
                " User success login, without error."
        );

        loggerProducerService.sendMessage(log);

        return GenericApiResponse.success(data, "LOGIN SUCCESSFULLY");
    }

    @Override
    public GenericApiResponse<Object> getLogout(LogoutRequest logoutRequest, HttpServletRequest httpServletRequest) {
        jwtService.revokeAuthAccessToken(httpServletRequest);
        jwtService.revokeAuthRefreshToken(logoutRequest);
        return GenericApiResponse.success(null, "LOGOUT SUCCESSFULLY");
    }

    @Override
    public GenericApiResponse<LoginResponse> getRefreshToken(RefreshTokenRequest refreshTokenRequest) {
        JWTClaimsSet claimsSet = jwtService.validateAndGetClaims(refreshTokenRequest.getRefreshToken());
        String username = claimsSet.getSubject();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ResponseCode.USER_NOT_FOUND, Translator.toLocale(ResponseCode.USER_NOT_FOUND.getMessageKey())));

        Map<String, Object> newClaims = new HashMap<>();
        newClaims.put("user_id", user.getIdf().toString());
        newClaims.put("roles", user.getRole().getName());

        TokenInfo newAccessToken = jwtService.generateToken(username, newClaims);
        Instant newAccessTokenExpiresIn = TimeHelper.toInstant(newAccessToken.expiresTime());

        LoginResponse data = new LoginResponse()
                .setUserIdf(user.getIdf())
                .setUserName(user.getUsername())
                .setUserFullName(user.getFullName())
                .setUserRole(user.getRole().getName())
                .setAccessToken(newAccessToken.token())
                .setUserAccessExpiresIn(newAccessTokenExpiresIn);

        return GenericApiResponse.success(data, "REFRESH TOKEN SUCCESSFULLY");
    }
}
