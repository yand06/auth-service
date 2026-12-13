package com.laawe.purchasing.auth.config;

import com.laawe.purchasing.auth.service.JWTService;
import com.laawe.purchasing.common.exception.BusinessException;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.text.ParseException;
import java.util.List;

import static com.laawe.purchasing.auth.constant.AppConstant.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JWTService jwtService;
    private final AuthenticationEntryPoint authenticationEntryPoint;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HEADER_AUTHORIZATION);
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith(HEADER_BEARER)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(HEADER_BEARER.length());
        try {
            JWTClaimsSet claims = jwtService.validateAndGetClaims(token);
            String tokenType = claims.getStringClaim(CLAIM_TOKEN_TYPE);
            if (StringUtils.hasText(tokenType) && !TOKEN_TYPE_ACCESS.equals(tokenType)) {
                throw new BadCredentialsException("Invalid token type");
            }

            String userId = claims.getStringClaim(CLAIM_USER_ID);
            if (!StringUtils.hasText(userId)) {
                userId = claims.getSubject();
            }

            String role = claims.getStringClaim(CLAIM_ROLES);
            List<SimpleGrantedAuthority> authorities = StringUtils.hasText(role)
                    ? List.of(new SimpleGrantedAuthority(ROLE_PREFIX + role.toUpperCase()))
                    : List.of();

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userId, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);

            filterChain.doFilter(request, response);
        } catch (BusinessException | ParseException | BadCredentialsException ex) {
            SecurityContextHolder.clearContext();
            log.warn("Rejected invalid JWT on {}: {}", request.getRequestURI(), ex.getMessage());
            authenticationEntryPoint.commence(request, response, new BadCredentialsException(ex.getMessage(), ex));
        }
    }
}
