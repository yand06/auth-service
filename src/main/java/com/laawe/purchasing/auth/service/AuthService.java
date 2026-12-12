package com.laawe.purchasing.auth.service;

import com.laawe.purchasing.auth.dto.request.LoginRequest;
import com.laawe.purchasing.auth.dto.request.LogoutRequest;
import com.laawe.purchasing.auth.dto.request.RefreshTokenRequest;
import com.laawe.purchasing.common.response.GenericApiResponse;
import jakarta.servlet.http.HttpServletRequest;

public interface AuthService {
    GenericApiResponse<?> getLogin(LoginRequest loginRequest, HttpServletRequest httpServletRequest);

    GenericApiResponse<?> getLogout(LogoutRequest logoutRequest, HttpServletRequest httpServletRequest);

    GenericApiResponse<?> getRefreshToken(RefreshTokenRequest refreshTokenRequest);
}
