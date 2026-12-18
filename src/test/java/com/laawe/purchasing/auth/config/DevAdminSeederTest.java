package com.laawe.purchasing.auth.config;

import com.laawe.purchasing.auth.entity.Role;
import com.laawe.purchasing.auth.entity.User;
import com.laawe.purchasing.auth.repository.RoleRepository;
import com.laawe.purchasing.auth.repository.UserRepository;
import com.laawe.purchasing.common.exception.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DevAdminSeederTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ApplicationArguments applicationArguments;

    private MockEnvironment environment;
    private DevAdminSeeder seeder;

    @BeforeEach
    void setUp() {
        environment = new MockEnvironment();
        environment.setProperty("dev.admin.username", "devadmin");
        environment.setProperty("dev.admin.email", "devadmin@example.com");
        environment.setProperty("dev.admin.phone-number", "+620000000001");
        seeder = new DevAdminSeeder(userRepository, roleRepository, passwordEncoder, environment);
    }

    @AfterEach
    void tearDown() {
        reset(userRepository, roleRepository, passwordEncoder, applicationArguments);
    }

    @Test
    void registersOnlyWhenPropertyEnabled() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(DevAdminSeeder.class)
                .withBean(UserRepository.class, () -> userRepository)
                .withBean(RoleRepository.class, () -> roleRepository)
                .withBean(PasswordEncoder.class, () -> passwordEncoder);

        runner.run(context -> assertThat(context).doesNotHaveBean(DevAdminSeeder.class));
        runner.withPropertyValues("dev.admin.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(DevAdminSeeder.class));
    }

    @Test
    void createsSuperuserAndAdminUserWhenMissing() {
        environment.setProperty("dev.admin.password", "StrongAdmin123!");
        when(userRepository.existsByUsername("devadmin")).thenReturn(false);
        when(userRepository.existsByEmail("devadmin@example.com")).thenReturn(false);
        when(userRepository.existsByPhoneNumber("+620000000001")).thenReturn(false);
        when(roleRepository.findByName("SUPERUSER")).thenReturn(Optional.empty());
        when(roleRepository.findByName("ADMIN")).thenReturn(Optional.empty());
        when(roleRepository.findByName("USER")).thenReturn(Optional.empty());
        when(roleRepository.save(any(Role.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(passwordEncoder.encode("StrongAdmin123!")).thenReturn("hashed-password");

        seeder.run(applicationArguments);

        ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository, times(3)).save(roleCaptor.capture());
        assertEquals(java.util.Set.of("SUPERUSER", "ADMIN", "USER"),
                roleCaptor.getAllValues().stream().map(Role::getName).collect(java.util.stream.Collectors.toSet()));
        assertTrue(roleCaptor.getAllValues().stream().allMatch(role -> role.getIdf() != null));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertEquals("devadmin", saved.getUsername());
        assertEquals("devadmin@example.com", saved.getEmail());
        assertEquals("+620000000001", saved.getPhoneNumber());
        assertEquals("hashed-password", saved.getPassword());
        assertNotEquals("StrongAdmin123!", saved.getPassword());
        assertEquals("SUPERUSER", saved.getRole().getName());
        assertEquals(1, saved.getStatus());
        assertEquals(Boolean.TRUE, saved.getIsAdmin());
        assertEquals(Boolean.FALSE, saved.getMustChangePassword());
        assertNotNull(saved.getIdf());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void reusesExistingSuperuserRole() {
        environment.setProperty("dev.admin.password", "StrongAdmin123!");
        Role role = Role.builder().name("SUPERUSER").build();
        when(userRepository.existsByUsername("devadmin")).thenReturn(false);
        when(userRepository.existsByEmail("devadmin@example.com")).thenReturn(false);
        when(userRepository.existsByPhoneNumber("+620000000001")).thenReturn(false);
        when(roleRepository.findByName("SUPERUSER")).thenReturn(Optional.of(role));
        when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(Role.builder().name("ADMIN").build()));
        when(roleRepository.findByName("USER")).thenReturn(Optional.of(Role.builder().name("USER").build()));
        when(passwordEncoder.encode(any())).thenReturn("hashed-password");

        seeder.run(applicationArguments);

        verify(roleRepository, never()).save(any());
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertSame(role, captor.getValue().getRole());
    }

    @Test
    void skipsWhenAdminAlreadyExists() {
        when(userRepository.existsByUsername("devadmin")).thenReturn(true);

        seeder.run(applicationArguments);

        verifyNoInteractions(roleRepository, passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    void failsWhenEmailOrPhoneBelongsToAnotherUser() {
        environment.setProperty("dev.admin.password", "StrongAdmin123!");
        when(userRepository.existsByUsername("devadmin")).thenReturn(false);
        when(userRepository.existsByEmail("devadmin@example.com")).thenReturn(true);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> seeder.run(applicationArguments));

        assertTrue(error.getMessage().contains("email or phone"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void failsWhenPasswordMissing() {
        when(userRepository.existsByUsername("devadmin")).thenReturn(false);
        when(userRepository.existsByEmail("devadmin@example.com")).thenReturn(false);
        when(userRepository.existsByPhoneNumber("+620000000001")).thenReturn(false);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> seeder.run(applicationArguments));

        assertTrue(error.getMessage().contains("dev.admin.password"));
        verifyNoInteractions(roleRepository, passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    void failsWhenPasswordIsWeak() {
        environment.setProperty("dev.admin.password", "weakpass");
        when(userRepository.existsByUsername("devadmin")).thenReturn(false);
        when(userRepository.existsByEmail("devadmin@example.com")).thenReturn(false);
        when(userRepository.existsByPhoneNumber("+620000000001")).thenReturn(false);

        assertThrows(BusinessException.class, () -> seeder.run(applicationArguments));

        verifyNoInteractions(roleRepository, passwordEncoder);
        verify(userRepository, never()).save(any());
    }
}
