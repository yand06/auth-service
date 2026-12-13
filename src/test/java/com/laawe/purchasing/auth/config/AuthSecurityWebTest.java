package com.laawe.purchasing.auth.config;

import com.laawe.purchasing.auth.controller.AdminUserController;
import com.laawe.purchasing.auth.dto.response.ProfileResponse;
import com.laawe.purchasing.auth.service.AdminUserService;
import com.laawe.purchasing.auth.service.JWTService;
import com.laawe.purchasing.common.exception.GlobalExceptionHandler;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminUserController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class AuthSecurityWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminUserService adminUserService;

    @MockitoBean
    private JWTService jwtService;

    @Test
    void profileRejectsForgedXUserIdWithoutBearerToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/user/me")
                        .header("X-User-ID", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("07"));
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
    }
}
