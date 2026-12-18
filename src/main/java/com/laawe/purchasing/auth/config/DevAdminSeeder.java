package com.laawe.purchasing.auth.config;

import com.laawe.purchasing.auth.entity.Role;
import com.laawe.purchasing.auth.entity.User;
import com.laawe.purchasing.auth.repository.RoleRepository;
import com.laawe.purchasing.auth.repository.UserRepository;
import com.laawe.purchasing.auth.util.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.laawe.purchasing.auth.constant.AppConstant.SUPERUSER_ROLE_NAME;

@Component
@ConditionalOnProperty(prefix = "dev.admin", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class DevAdminSeeder implements ApplicationRunner {

    private static final int ACTIVE_STATUS = 1;
    private static final String ADMIN_ROLE_NAME = "ADMIN";
    private static final String USER_ROLE_NAME = "USER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String username = environment.getProperty("dev.admin.username", "devadmin");
        if (userRepository.existsByUsername(username)) {
            log.info("Dev admin '{}' already exists; skipping", username);
            return;
        }

        String email = environment.getProperty("dev.admin.email", "devadmin@example.com");
        String phoneNumber = environment.getProperty("dev.admin.phone-number", "+620000000001");
        if (userRepository.existsByEmail(email) || userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new IllegalStateException("Dev admin email or phone number already belongs to another user");
        }

        String password = environment.getProperty("dev.admin.password");
        if (!StringUtils.hasText(password)) {
            throw new IllegalStateException("dev.admin.password is required when dev admin seeding is enabled");
        }
        PasswordPolicy.validate(password);

        Role role = ensureRole(SUPERUSER_ROLE_NAME);
        ensureRole(ADMIN_ROLE_NAME);
        ensureRole(USER_ROLE_NAME);

        User user = User.builder()
                .idf(UUID.randomUUID())
                .username(username)
                .phoneNumber(phoneNumber)
                .email(email)
                .password(passwordEncoder.encode(password))
                .fullName(environment.getProperty("dev.admin.full-name", "Dev Admin"))
                .role(role)
                .status(ACTIVE_STATUS)
                .createdAt(LocalDateTime.now())
                .isAdmin(true)
                .mustChangePassword(false)
                .employeeId(environment.getProperty("dev.admin.employee-id", "DEV-ADMIN"))
                .build();
        userRepository.save(user);
        log.info("Created dev admin '{}'", username);
    }

    private Role ensureRole(String name) {
        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(Role.builder()
                        .idf(UUID.randomUUID())
                        .name(name)
                        .description(name + " role")
                        .build()));
    }
}
