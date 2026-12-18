package com.laawe.purchasing.auth.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.laawe.purchasing.auth.constant.AppConstant.*;

@Entity
@Table(name = TABLE_USER, schema = PUBLIC)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = USER_ID)
    private Long id;

    @Column(name = USER_IDF, unique = true, nullable = false)
    private UUID idf;

    @Column(name = USER_USERNAME, unique = true, nullable = false)
    private String username;

    @Column(name = USER_PHONE_NUMBER, unique = true, nullable = false)
    private String phoneNumber;

    @Column(name = USER_EMAIL, unique = true, nullable = false)
    private String email;

    @Column(name = USER_PASSWORD_HASH, nullable = false)
    private String password;

    @Column(name = USER_FULL_NAME)
    private String fullName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = USER_ROLE_ID, nullable = false)
    private Role role;

    @Column(name = USER_STATUS)
    private Integer status;

    @Column(name = USER_CREATED_AT, updatable = false)
    private LocalDateTime createdAt;

    @Builder.Default
    @Column(name = USER_IS_ADMIN)
    private Boolean isAdmin = false;

    @Builder.Default
    @Column(name = USER_MUST_CHANGE_PASSWORD, nullable = false)
    private Boolean mustChangePassword = false;

    @Column(name = USER_EMPLOYEE_ID)
    private String employeeId;
}
