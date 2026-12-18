package com.laawe.purchasing.auth.service;

import com.laawe.purchasing.auth.dto.request.ChangePasswordRequest;
import com.laawe.purchasing.auth.dto.request.UserRegisterRequest;
import com.laawe.purchasing.auth.dto.response.RegisterUserResponse;
import com.laawe.purchasing.common.response.GenericApiResponse;

public interface AdminUserService {
    GenericApiResponse<?> getProfile(String loggedInUserIdf);
    GenericApiResponse<RegisterUserResponse> getRegister(UserRegisterRequest userRegisterRequest, String loggedInUserIdf);
    GenericApiResponse<?> changePassword(ChangePasswordRequest changePasswordRequest, String loggedInUserIdf);
    GenericApiResponse<?> getAllUsers(String loggedInUserIdf, int page, int size);
}
