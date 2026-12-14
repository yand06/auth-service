package com.laawe.purchasing.auth.config;

import com.laawe.purchasing.auth.controller.AdminUserController;
import com.laawe.purchasing.auth.controller.ProtectedTestController;
import com.laawe.purchasing.auth.dto.response.ProfileResponse;
import com.laawe.purchasing.auth.service.AdminUserService;
import com.laawe.purchasing.auth.service.JWTService;
import com.laawe.purchasing.common.constant.GatewayHeaders;
import com.laawe.purchasing.common.exception.GlobalExceptionHandler;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.common.security.GatewayHeaderAuthenticationFilter;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AdminUserController.class, ProtectedTestController.class})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        GlobalExceptionHandler.class,
        SecurityExceptionHandler.class
})
@ActiveProfiles("test")
class AuthSecurityWebTest {

    private static final String GATEWAY_SECRET = "test-gateway-secret";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilterRegistration;

    @MockitoBean
    private AdminUserService adminUserService;

    @MockitoBean
    private JWTService jwtService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void jwtFilterIsNotAutoRegisteredAsServletFilter() {
        assertThat(jwtAuthenticationFilterRegistration.isEnabled()).isFalse();
    }

    @Test
    void profileRejectsForgedXUserIdWithoutBearerToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/user/me")
                        .header("X-User-ID", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profileRejectsForgedXUserIdWithInvalidGatewaySecret() throws Exception {
        mockMvc.perform(get("/api/v1/auth/user/me")
                        .header(GatewayHeaders.GATEWAY_SECRET, "wrong-secret")
                        .header(GatewayHeaders.USER_ID, UUID.randomUUID().toString())
                        .header(GatewayHeaders.USER_ROLES, "ROLE_ADMIN"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profileAllowsValidBearerAccessToken() throws Exception {
        UUID userId = UUID.randomUUID();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("johndoe")
                .claim("user_id", userId.toString())
                .claim("roles", "USER")
                .claim("token_type", "access")
                .build();

        when(jwtService.validateAndGetClaims("valid-token")).thenReturn(claims);
        ProfileResponse profile = new ProfileResponse(
                userId, "johndoe", "John Doe", "john@example.com", "08123",
                "ACTIVE", false, "USER", "IT-USE-001", "IT", null, LocalDateTime.now(), "HQ"
        );
        doReturn(GenericApiResponse.success(profile, "OK"))
                .when(adminUserService).getProfile(userId.toString());

        mockMvc.perform(get("/api/v1/auth/user/me")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userName").value("johndoe"));

        verify(jwtService, times(1)).validateAndGetClaims("valid-token");
    }

    @Test
    void roleGuardedEndpointWithoutCredentialsReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/auth/test/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("07"));
    }

    @Test
    void roleGuardedEndpointWithWrongRoleReturnsForbidden() throws Exception {
        when(jwtService.validateAndGetClaims("user-token")).thenReturn(claimsWithRole("USER"));

        mockMvc.perform(get("/api/v1/auth/test/protected")
                        .header("Authorization", "Bearer user-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("06"));
    }

    @Test
    void roleGuardedEndpointWithAdminRoleReturnsOk() throws Exception {
        when(jwtService.validateAndGetClaims("admin-token")).thenReturn(claimsWithRole("ADMIN"));

        mockMvc.perform(get("/api/v1/auth/test/protected")
                        .header("Authorization", "Bearer admin-token"))
                .andExpect(status().isOk());
    }

    private JWTClaimsSet claimsWithRole(String role) {
        return new JWTClaimsSet.Builder()
                .subject("johndoe")
                .claim("user_id", UUID.randomUUID().toString())
                .claim("roles", role)
                .claim("token_type", "access")
                .build();
    }

    @Test
    void gatewaySecretIsStrippedOnErrorDispatch() throws Exception {
        assertGatewaySecretStripped(DispatcherType.ERROR);
    }

    @Test
    void gatewaySecretIsStrippedOnAsyncDispatch() throws Exception {
        assertGatewaySecretStripped(DispatcherType.ASYNC);
    }

    private void assertGatewaySecretStripped(DispatcherType dispatcherType) throws Exception {
        SecurityContextHolder.clearContext();
        GatewayHeaderAuthenticationFilter filter = new GatewayHeaderAuthenticationFilter(GATEWAY_SECRET);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setDispatcherType(dispatcherType);
        request.addHeader(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET);
        request.addHeader(GatewayHeaders.USER_ID, "user-1");
        request.addHeader(GatewayHeaders.USER_ROLES, "ROLE_ADMIN");
        MockFilterChain filterChain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), filterChain);

        HttpServletRequest chained = (HttpServletRequest) filterChain.getRequest();
        assertThat(chained).isNotNull();
        assertThat(chained.getHeader(GatewayHeaders.GATEWAY_SECRET)).isNull();
    }
}
