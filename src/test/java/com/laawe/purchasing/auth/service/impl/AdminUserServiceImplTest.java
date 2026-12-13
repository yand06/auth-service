package com.laawe.purchasing.auth.service.impl;

import com.laawe.purchasing.auth.dto.request.ChangePasswordRequest;
import com.laawe.purchasing.auth.dto.request.UserRegisterRequest;
import com.laawe.purchasing.auth.entity.User;
import com.laawe.purchasing.auth.repository.RoleRepository;
import com.laawe.purchasing.auth.repository.UserDetailRepository;
import com.laawe.purchasing.auth.repository.UserRepository;
import com.laawe.purchasing.auth.service.kafka.producer.LoggerProducerService;
import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserDetailRepository userDetailRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private LoggerProducerService loggerProducerService;

    @InjectMocks
    private AdminUserServiceImpl adminUserService;

    @Test
    void registerThrowsForbiddenInsteadOfNpeWhenIsAdminNull() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.isUserAdmin(actorId)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminUserService.getRegister(new UserRegisterRequest(), actorId.toString()));
        assertEquals(ResponseCode.FORBIDDEN, ex.getResponseCode());
    }

    @Test
    void getAllUsersThrowsForbiddenInsteadOfNpeWhenRoleNull() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.isSuperUser(actorId)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminUserService.getAllUsers(actorId.toString(), 1, 10));
        assertEquals(ResponseCode.FORBIDDEN, ex.getResponseCode());
    }

    @Test
    void changePasswordEmitsRedactedAuditLog() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .id(1L)
                .idf(userId)
                .username("johndoe")
                .password("old-hash")
                .build();

        when(userRepository.findByIdf(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldPass", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("newPass", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("newPass")).thenReturn("new-hash");

        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("oldPass");
        req.setNewPassword("newPass");

        adminUserService.changePassword(req, userId.toString());

        ArgumentCaptor<LogRequest> captor = ArgumentCaptor.forClass(LogRequest.class);
        verify(loggerProducerService).sendMessage(captor.capture());
        assertEquals("USER_PASSWORD_CHANGED", captor.getValue().getAuditLogAction());
        assertFalse(captor.getValue().getAuditLogNewData().toString().contains("newPass"));
    }
}
