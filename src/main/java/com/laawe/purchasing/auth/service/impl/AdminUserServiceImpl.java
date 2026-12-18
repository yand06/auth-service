package com.laawe.purchasing.auth.service.impl;

import com.laawe.purchasing.auth.dto.AllUsersDTO;
import com.laawe.purchasing.auth.dto.UserProfileDTO;
import com.laawe.purchasing.auth.dto.request.ChangePasswordRequest;
import com.laawe.purchasing.auth.dto.request.UserRegisterRequest;
import com.laawe.purchasing.auth.dto.response.AllUsersResponse;
import com.laawe.purchasing.auth.dto.response.ProfileResponse;
import com.laawe.purchasing.auth.dto.response.RegisterUserResponse;
import com.laawe.purchasing.auth.entity.Role;
import com.laawe.purchasing.auth.entity.User;
import com.laawe.purchasing.auth.entity.UserDetail;
import com.laawe.purchasing.auth.repository.RoleRepository;
import com.laawe.purchasing.auth.repository.UserDetailRepository;
import com.laawe.purchasing.auth.repository.UserRepository;
import com.laawe.purchasing.auth.service.AdminUserService;
import com.laawe.purchasing.auth.service.kafka.producer.LoggerProducerService;
import com.laawe.purchasing.auth.util.LogRequestBuilderHelper;
import com.laawe.purchasing.auth.util.PasswordPolicy;
import com.laawe.purchasing.auth.util.TempPasswordGenerator;
import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.i18n.Translator;
import com.laawe.purchasing.common.response.GenericApiResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static com.laawe.purchasing.auth.constant.AppConstant.*;
import static com.laawe.purchasing.auth.util.GeneralHelper.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminUserServiceImpl implements AdminUserService {

    private final UserRepository userRepository;
    private final UserDetailRepository userDetailRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoggerProducerService loggerProducerService;

    @Override
    public GenericApiResponse<ProfileResponse> getProfile(String loggedInUserIdf) {
        log.info("RECEIVE REQUEST TO GET PROFILE {}", loggedInUserIdf);

        UserProfileDTO userDetail = userDetailRepository.findProfileByUserIdf(UUID.fromString(loggedInUserIdf))
                .orElseThrow(() -> new BusinessException(
                        ResponseCode.USER_NOT_FOUND,
                        Translator.toLocale(ResponseCode.USER_NOT_FOUND.getMessageKey()))
                );

        log.info("SUCCESS GET PROFILE {}", loggedInUserIdf);

        return GenericApiResponse.success(
                new ProfileResponse(
                        userDetail.userIdf(),
                        userDetail.username(),
                        userDetail.fullName(),
                        userDetail.email(),
                        userDetail.phoneNumber(),
                        extractUserStatus(userDetail.status()),
                        userDetail.isAdmin(),
                        userDetail.roleName(),
                        userDetail.employeeId(),
                        userDetail.departmentName(),
                        userDetail.avatar(),
                        userDetail.createdAt(),
                        userDetail.officeLocation()
                ),
                "SUCCESSFULLY GET PROFILE DATA"
        );
    }

    @Override
    @Transactional
    public GenericApiResponse<RegisterUserResponse> getRegister(UserRegisterRequest userRegisterRequest, String loggedInUserIdf) {
        if (!Boolean.TRUE.equals(isUserAdmin(loggedInUserIdf, userRepository))) {
            throw new BusinessException(ResponseCode.FORBIDDEN, Translator.toLocale(ResponseCode.FORBIDDEN.getMessageKey()));
        }

        if (userRepository.existsByUsername(userRegisterRequest.getUserUsername())) {
            throw new BusinessException(ResponseCode.USERNAME_EXISTS, Translator.toLocale(ResponseCode.USERNAME_EXISTS.getMessageKey()));
        }

        if (userRepository.existsByEmail(userRegisterRequest.getUserEmail())) {
            throw new BusinessException(ResponseCode.EMAIL_EXISTS, Translator.toLocale(ResponseCode.EMAIL_EXISTS.getMessageKey()));
        }

        if (userRepository.existsByPhoneNumber(userRegisterRequest.getUserPhoneNumber())) {
            throw new BusinessException(ResponseCode.PHONE_NUMBER_EXISTS, Translator.toLocale(ResponseCode.PHONE_NUMBER_EXISTS.getMessageKey()));
        }

        Role role = roleRepository.findByName(userRegisterRequest.getUserRole().toUpperCase())
                .orElseThrow(() -> new BusinessException(ResponseCode.ROLE_NOT_FOUND, Translator.toLocale(ResponseCode.ROLE_NOT_FOUND.getMessageKey())));

        String tempPassword = TempPasswordGenerator.generate();
        String hashedPassword = passwordEncoder.encode(tempPassword);
        String employeeID = generateEmployeeId(userRegisterRequest.getUserDepartmentName(), userRegisterRequest.getUserRole().toUpperCase(), userRepository);

        User newUser = User.builder()
                .idf(UUID.randomUUID())
                .username(userRegisterRequest.getUserUsername())
                .email(userRegisterRequest.getUserEmail())
                .password(hashedPassword)
                .fullName(userRegisterRequest.getUserFullName())
                .role(role)
                .status(userRegisterRequest.getUserStatus())
                .isAdmin(userRegisterRequest.getUserIsAdmin())
                .phoneNumber(userRegisterRequest.getUserPhoneNumber())
                .createdAt(LocalDateTime.now())
                .employeeId(employeeID)
                .mustChangePassword(true)
                .build();

        UserDetail newUserDetail = UserDetail.builder()
                .userDetailIdf(UUID.randomUUID())
                .user(newUser)
                .userAvatar(userRegisterRequest.getUserAvatar())
                .userOfficeLocation(userRegisterRequest.getUserOfficeLocation())
                .userDetailDepartmentName(userRegisterRequest.getUserDepartmentName())
                .userDetailCreatedAt(LocalDateTime.now())
                .build();

        userRepository.save(newUser);
        userDetailRepository.save(newUserDetail);

        LogRequest auditLog = LogRequestBuilderHelper.buildDataChangeLog(
                "USER_REGISTERED",
                TABLE_USER,
                newUser.getIdf(),
                null,
                Map.of(
                        "username", newUser.getUsername(),
                        "role", role.getName(),
                        "employeeId", employeeID
                ),
                loggedInUserIdf
        );
        loggerProducerService.sendMessage(auditLog);

        return GenericApiResponse.success(
                new RegisterUserResponse(newUser.getUsername(), employeeID, tempPassword),
                "SUCCESSFULLY REGISTER USER"
        );
    }

    @Override
    @Transactional
    public GenericApiResponse<?> changePassword(ChangePasswordRequest changePasswordRequest, String loggedInUserIdf) {
        User user = userRepository.findByIdf(UUID.fromString(loggedInUserIdf))
                .orElseThrow(() -> new BusinessException(
                        ResponseCode.USER_NOT_FOUND,
                        Translator.toLocale(ResponseCode.USER_NOT_FOUND.getMessageKey()))
                );

        if (!passwordEncoder.matches(changePasswordRequest.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException(
                    ResponseCode.INVALID_PASSWORD,
                    Translator.toLocale(ResponseCode.INVALID_PASSWORD.getMessageKey())
            );
        }

        if (passwordEncoder.matches(changePasswordRequest.getNewPassword(), user.getPassword())) {
            throw new BusinessException(
                    ResponseCode.PASSWORD_MUST_BE_DIFFERENT,
                    Translator.toLocale(ResponseCode.PASSWORD_MUST_BE_DIFFERENT.getMessageKey())
            );
        }

        PasswordPolicy.validate(changePasswordRequest.getNewPassword());

        String newPassword = passwordEncoder.encode(changePasswordRequest.getNewPassword());
        user.setPassword(newPassword);
        user.setMustChangePassword(false);
        userRepository.save(user);

        LogRequest auditLog = LogRequestBuilderHelper.buildDataChangeLog(
                "USER_PASSWORD_CHANGED",
                TABLE_USER,
                user.getIdf(),
                Map.of("password", "[PROTECTED]"),
                Map.of("password", "[UPDATED]"),
                user.getUsername()
        );
        loggerProducerService.sendMessage(auditLog);

        return GenericApiResponse.success(null, "SUCCESSFULLY CHANGE PASSWORD");
    }

    @Override
    public GenericApiResponse<?> getAllUsers(String loggedInUserIdf, int page, int size) {
        log.info("RECEIVED ALL USERS REQUEST BY USERS {}", loggedInUserIdf);

        if (!SUPERUSER_ROLE_NAME.equals(isSuperUser(UUID.fromString(loggedInUserIdf), userRepository))) {
            throw new BusinessException(ResponseCode.FORBIDDEN, Translator.toLocale(ResponseCode.FORBIDDEN.getMessageKey()));
        }

        if (page < 1) page = 1;
        if (size < 1) size = 10;
        if (size > 100) size = 100;
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by("createdAt").descending());

        Page<AllUsersDTO> usersData = userRepository.findAllIsSuperUsers(pageable);

        Page<AllUsersResponse> data = usersData.map(user -> new AllUsersResponse(
                user.idf(),
                user.fullName(),
                user.email(),
                user.phoneNumber(),
                user.roleName(),
                user.employeeId(),
                user.username(),
                extractUserStatus(user.statusCode()),
                user.userDetailDepartmentName(),
                user.userOfficeLocation(),
                user.isAdmin(),
                user.createdAt()
        ));

        log.info("SUCCESS GET ALL USERS DATA BY USERS {}", loggedInUserIdf);

        return GenericApiResponse.success(data, "SUCCESSFULLY GET ALL USERS");
    }
}
