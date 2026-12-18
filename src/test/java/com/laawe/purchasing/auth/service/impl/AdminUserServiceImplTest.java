package com.laawe.purchasing.auth.service.impl;

import com.laawe.purchasing.auth.dto.request.ChangePasswordRequest;
import com.laawe.purchasing.auth.dto.request.UserRegisterRequest;
import com.laawe.purchasing.auth.dto.response.RegisterUserResponse;
import com.laawe.purchasing.auth.entity.Role;
import com.laawe.purchasing.auth.entity.User;
import com.laawe.purchasing.auth.repository.RoleRepository;
import com.laawe.purchasing.auth.repository.UserDetailRepository;
import com.laawe.purchasing.auth.repository.UserRepository;
import com.laawe.purchasing.auth.service.kafka.producer.LoggerProducerService;
import com.laawe.purchasing.auth.util.PasswordPolicy;
import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.response.GenericApiResponse;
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
import static org.mockito.ArgumentMatchers.anyString;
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
        when(passwordEncoder.matches("StrongPass123!", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123!")).thenReturn("new-hash");

        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("oldPass");
        req.setNewPassword("StrongPass123!");

        adminUserService.changePassword(req, userId.toString());

        ArgumentCaptor<LogRequest> captor = ArgumentCaptor.forClass(LogRequest.class);
        verify(loggerProducerService).sendMessage(captor.capture());
        assertEquals("USER_PASSWORD_CHANGED", captor.getValue().getAuditLogAction());
        assertFalse(captor.getValue().getAuditLogNewData().toString().contains("StrongPass123!"));
    }

    @Test
    void changePasswordRejectsWeakPasswordWithoutSaving() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .id(1L)
                .idf(userId)
                .username("johndoe")
                .password("old-hash")
                .mustChangePassword(true)
                .build();

        when(userRepository.findByIdf(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldPass", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("weakpass", "old-hash")).thenReturn(false);

        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("oldPass");
        req.setNewPassword("weakpass");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminUserService.changePassword(req, userId.toString()));

        assertEquals(ResponseCode.WEAK_PASSWORD, ex.getResponseCode());
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(anyString());
        verifyNoInteractions(loggerProducerService);
        assertEquals("old-hash", user.getPassword());
        assertTrue(user.getMustChangePassword());
    }

    @Test
    void changePasswordRejectsLongAllLowercasePasswordWithoutSaving() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .id(1L)
                .idf(userId)
                .username("johndoe")
                .password("old-hash")
                .mustChangePassword(true)
                .build();

        when(userRepository.findByIdf(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldPass", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("alllowercase12", "old-hash")).thenReturn(false);

        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("oldPass");
        req.setNewPassword("alllowercase12");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminUserService.changePassword(req, userId.toString()));

        assertEquals(ResponseCode.WEAK_PASSWORD, ex.getResponseCode());
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(anyString());
        verifyNoInteractions(loggerProducerService);
    }

    @Test
    void changePasswordClearsMustChangePasswordFlag() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .id(1L)
                .idf(userId)
                .username("johndoe")
                .password("old-hash")
                .mustChangePassword(true)
                .build();

        when(userRepository.findByIdf(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldPass", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("StrongPass123!", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123!")).thenReturn("new-hash");

        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("oldPass");
        req.setNewPassword("StrongPass123!");

        adminUserService.changePassword(req, userId.toString());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(1)).save(userCaptor.capture());
        verify(passwordEncoder).encode("StrongPass123!");

        User saved = userCaptor.getValue();
        assertFalse(saved.getMustChangePassword());
        assertEquals("new-hash", saved.getPassword());
    }

    @Test
    void changePasswordRejectsSamePasswordBeforePolicyCheck() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .id(1L)
                .idf(userId)
                .username("johndoe")
                .password("old-hash")
                .mustChangePassword(true)
                .build();

        when(userRepository.findByIdf(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("weakpass", "old-hash")).thenReturn(true);

        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("weakpass");
        req.setNewPassword("weakpass");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminUserService.changePassword(req, userId.toString()));

        assertEquals(ResponseCode.PASSWORD_MUST_BE_DIFFERENT, ex.getResponseCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerStoresHashedTempPasswordAndReturnsPlaintextOnce() {
        UUID actorId = UUID.randomUUID();
        String username = "johndoe";
        String email = "john.doe@example.com";
        String phone = "081234567890";
        UserRegisterRequest request = registerRequest(username, email, phone);
        stubSuccessfulRegistration(actorId, username, email, phone);
        when(userRepository.getNextEmployeeSequence()).thenReturn(7L);
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "hashed:" + inv.getArgument(0));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);

        GenericApiResponse<?> result = adminUserService.getRegister(request, actorId.toString());

        verify(userRepository).save(userCaptor.capture());
        verify(passwordEncoder).encode(anyString());
        User saved = userCaptor.getValue();
        RegisterUserResponse response = assertInstanceOf(RegisterUserResponse.class, result.getData());

        assertEquals("SUCCESSFULLY REGISTER USER", result.getMessage());
        assertNotNull(response.tempPassword());
        assertTrue(response.tempPassword().matches("^[A-Za-z0-9]{16}$"));
        assertTrue(PasswordPolicy.isValid(response.tempPassword()));
        assertEquals("hashed:" + response.tempPassword(), saved.getPassword());
        assertNotEquals(response.tempPassword(), saved.getPassword());
        assertEquals(Boolean.TRUE, saved.getMustChangePassword());
        assertEquals(username, response.username());
        assertEquals(saved.getEmployeeId(), response.employeeId());
        assertEquals(username, saved.getUsername());
    }

    @Test
    void registerDoesNotLogTempPassword() {
        UUID actorId = UUID.randomUUID();
        String username = "janedoe";
        String email = "jane.doe@example.com";
        String phone = "081234567891";
        UserRegisterRequest request = registerRequest(username, email, phone);
        stubSuccessfulRegistration(actorId, username, email, phone);
        when(userRepository.getNextEmployeeSequence()).thenReturn(8L);
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "hashed:" + inv.getArgument(0));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        ArgumentCaptor<LogRequest> logCaptor = ArgumentCaptor.forClass(LogRequest.class);

        GenericApiResponse<?> result = adminUserService.getRegister(request, actorId.toString());

        verify(userRepository).save(userCaptor.capture());
        verify(loggerProducerService).sendMessage(logCaptor.capture());
        RegisterUserResponse response = assertInstanceOf(RegisterUserResponse.class, result.getData());
        String auditData = logCaptor.getValue().getAuditLogNewData().toString();

        assertEquals("USER_REGISTERED", logCaptor.getValue().getAuditLogAction());
        assertFalse(auditData.contains(response.tempPassword()));
        assertFalse(auditData.contains(userCaptor.getValue().getPassword()));
    }

    @Test
    void registerGeneratesDifferentTempPasswordsForDifferentUsers() {
        UUID actorId = UUID.randomUUID();
        UserRegisterRequest first = registerRequest("johndoe", "john.doe@example.com", "081234567890");
        UserRegisterRequest second = registerRequest("janedoe", "jane.doe@example.com", "081234567891");
        stubSuccessfulRegistration(actorId, "johndoe", "john.doe@example.com", "081234567890");
        stubSuccessfulRegistration(actorId, "janedoe", "jane.doe@example.com", "081234567891");
        when(userRepository.getNextEmployeeSequence()).thenReturn(7L, 8L);
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "hashed:" + inv.getArgument(0));

        RegisterUserResponse firstResponse = assertInstanceOf(RegisterUserResponse.class,
                adminUserService.getRegister(first, actorId.toString()).getData());
        RegisterUserResponse secondResponse = assertInstanceOf(RegisterUserResponse.class,
                adminUserService.getRegister(second, actorId.toString()).getData());

        assertNotEquals(firstResponse.tempPassword(), secondResponse.tempPassword());
    }

    private UserRegisterRequest registerRequest(String username, String email, String phone) {
        UserRegisterRequest request = new UserRegisterRequest();
        request.setUserUsername(username);
        request.setUserEmail(email);
        request.setUserPhoneNumber(phone);
        request.setUserFullName("John Doe");
        request.setUserRole("ADMIN");
        request.setUserStatus(1);
        request.setUserIsAdmin(false);
        request.setUserDepartmentName("Engineering");
        request.setUserOfficeLocation("Jakarta");
        return request;
    }

    private void stubSuccessfulRegistration(UUID actorId, String username, String email, String phone) {
        when(userRepository.isUserAdmin(actorId)).thenReturn(true);
        when(userRepository.existsByUsername(username)).thenReturn(false);
        when(userRepository.existsByEmail(email)).thenReturn(false);
        when(userRepository.existsByPhoneNumber(phone)).thenReturn(false);
        when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(Role.builder().name("ADMIN").build()));
    }
}
