package com.laawe.purchasing.auth.service.impl;

import com.laawe.purchasing.auth.config.JwtConfig;
import com.laawe.purchasing.auth.dto.request.LogoutRequest;
import com.laawe.purchasing.auth.dto.response.TokenInfo;
import com.laawe.purchasing.auth.service.JWTService;
import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.i18n.Translator;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.laawe.purchasing.auth.constant.AppConstant.*;

@RequiredArgsConstructor
@Slf4j
@Service
public class JWTServiceImpl implements JWTService {

    private final JwtConfig jwtConfig;
    private final StringRedisTemplate redisTemplate;

    private volatile JWSSigner signer;
    private volatile JWSVerifier verifier;

    @PostConstruct
    public void init() {
        byte[] secretBytes = jwtConfig.getSecret().getBytes(StandardCharsets.UTF_8);
        try {
            this.signer = new MACSigner(secretBytes);
            this.verifier = new MACVerifier(secretBytes);
        } catch (JOSEException e) {
            throw new IllegalStateException("Failed to initialize JWT signer/verifier", e);
        }
    }

    private JWSSigner getSigner() {
        if (signer == null) {
            init();
        }
        return signer;
    }

    private JWSVerifier getVerifier() {
        if (verifier == null) {
            init();
        }
        return verifier;
    }

    @Override
    public TokenInfo generateToken(String username, Map<String, Object> claims) {
        Map<String, Object> accessClaims = new HashMap<>();
        if (claims != null) {
            accessClaims.putAll(claims);
        }
        accessClaims.put(CLAIM_USERNAME, username);
        accessClaims.put(CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS);

        long expirationMs = jwtConfig.getExpiration() != null ? jwtConfig.getExpiration() : ONE_HOURS_IN_MILLISECONDS;
        return buildAndSignToken(username, accessClaims, expirationMs);
    }

    @Override
    public TokenInfo generateRefreshToken(String username, Map<String, Object> claims) {
        Map<String, Object> refreshTokenClaims = new HashMap<>();
        if (claims != null && claims.containsKey(CLAIM_USER_ID)) {
            refreshTokenClaims.put(CLAIM_USER_ID, claims.get(CLAIM_USER_ID));
        }
        if (claims != null && claims.containsKey(CLAIM_MUST_CHANGE_PASSWORD)) {
            refreshTokenClaims.put(CLAIM_MUST_CHANGE_PASSWORD, claims.get(CLAIM_MUST_CHANGE_PASSWORD));
        }
        refreshTokenClaims.put(CLAIM_USERNAME, username);
        refreshTokenClaims.put(CLAIM_TOKEN_TYPE, TOKEN_TYPE_REFRESH);

        long refreshExpirationMs = jwtConfig.getRefreshExpiration() != null
                ? jwtConfig.getRefreshExpiration()
                : SEVEN_DAYS_IN_MILLISECONDS;
        return buildAndSignToken(username, refreshTokenClaims, refreshExpirationMs);
    }

    @Override
    public String revokeAuthAccessToken(HttpServletRequest serverHttpRequest) {
        String token = resolveToken(serverHttpRequest);
        if (!StringUtils.hasText(token)) {
            return null;
        }
        return revokeToken(token);
    }

    @Override
    public String revokeAuthRefreshToken(LogoutRequest logoutRequest) {
        String token = logoutRequest.getSecurityKey();
        if (!StringUtils.hasText(token)) {
            return null;
        }
        return revokeToken(token);
    }

    private String revokeToken(String token) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(token);
            if (!signedJWT.verify(getVerifier())) {
                throw new BusinessException(ResponseCode.UNAUTHORIZED, Translator.toLocale(ResponseCode.UNAUTHORIZED.getMessageKey()));
            }

            JWTClaimsSet claimsSet = signedJWT.getJWTClaimsSet();
            String jti = claimsSet.getJWTID();
            Date expiration = claimsSet.getExpirationTime();
            String subject = claimsSet.getSubject();

            if (!StringUtils.hasText(jti) || expiration == null) {
                return subject;
            }

            long ttlMs = Math.max(0L, expiration.getTime() - System.currentTimeMillis());
            if (ttlMs <= 0) {
                return subject;
            }

            redisTemplate.opsForValue().set(BL_PREFIX + jti, EMPTY, Duration.ofMillis(ttlMs));
            log.info("TOKEN REVOKED SUCCESSFULLY --- jti = {} ttlMs = {}", jti, ttlMs);
            return subject;
        } catch (BusinessException e) {
            throw e;
        } catch (ParseException | JOSEException e) {
            throw new BusinessException(ResponseCode.BAD_REQUEST, "FAILED TO REVOKE TOKEN");
        }
    }

    private TokenInfo buildAndSignToken(String username, Map<String, Object> claims, Long expirationMillis) {
        try {
            String issuer = StringUtils.hasText(jwtConfig.getIssuer()) ? jwtConfig.getIssuer() : "http://localhost:8081";
            long now = System.currentTimeMillis();

            JWTClaimsSet.Builder claimsBuilder = new JWTClaimsSet.Builder()
                    .jwtID(UUID.randomUUID().toString())
                    .subject(username)
                    .issuer(issuer)
                    .issueTime(new Date(now))
                    .expirationTime(new Date(now + expirationMillis));

            if (claims != null) {
                for (Map.Entry<String, Object> entry : claims.entrySet()) {
                    claimsBuilder.claim(entry.getKey(), entry.getValue());
                }
            }

            JWTClaimsSet claimsSet = claimsBuilder.build();
            Long expirationTime = claimsSet.getExpirationTime().getTime();

            SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claimsSet);
            signedJWT.sign(getSigner());

            return new TokenInfo(signedJWT.serialize(), expirationTime);
        } catch (JOSEException e) {
            throw new IllegalStateException("FAILED TO GENERATE TOKEN", e);
        }
    }

    @Override
    public JWTClaimsSet validateAndGetClaims(String token) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(token);
            if (!signedJWT.verify(getVerifier())) {
                throw new BusinessException(ResponseCode.UNAUTHORIZED, Translator.toLocale(ResponseCode.UNAUTHORIZED.getMessageKey()));
            }

            JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
            Date expiration = claims.getExpirationTime();
            if (expiration == null || !new Date().before(expiration)) {
                throw new BusinessException(ResponseCode.UNAUTHORIZED, Translator.toLocale(ResponseCode.UNAUTHORIZED.getMessageKey()));
            }

            String jti = claims.getJWTID();
            if (StringUtils.hasText(jti) && isTokenBlacklisted(jti)) {
                throw new BusinessException(ResponseCode.UNAUTHORIZED, Translator.toLocale(ResponseCode.UNAUTHORIZED.getMessageKey()));
            }

            return claims;
        } catch (BusinessException e) {
            throw e;
        } catch (ParseException | JOSEException e) {
            throw new BusinessException(ResponseCode.UNAUTHORIZED, Translator.toLocale(ResponseCode.UNAUTHORIZED.getMessageKey()));
        }
    }

    @Override
    public JWTClaimsSet validateRefreshToken(String token) {
        JWTClaimsSet claims = validateAndGetClaims(token);
        try {
            String tokenType = claims.getStringClaim(CLAIM_TOKEN_TYPE);
            if (!TOKEN_TYPE_REFRESH.equals(tokenType)) {
                throw new BusinessException(ResponseCode.UNAUTHORIZED, Translator.toLocale(ResponseCode.UNAUTHORIZED.getMessageKey()));
            }
            return claims;
        } catch (ParseException e) {
            throw new BusinessException(ResponseCode.UNAUTHORIZED, Translator.toLocale(ResponseCode.UNAUTHORIZED.getMessageKey()));
        }
    }

    @Override
    public boolean isTokenBlacklisted(String jti) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(BL_PREFIX + jti));
    }

    private String resolveToken(HttpServletRequest request) {
        String bearerToken = request.getHeader(HEADER_AUTHORIZATION);
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(HEADER_BEARER)) {
            return bearerToken.substring(HEADER_BEARER.length());
        }
        return null;
    }
}
