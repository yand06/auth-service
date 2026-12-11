package com.laawe.purchasing.auth.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class UserRegisterRequest {
    @Schema(description = "Login username", example = "johndoe")
    @NotBlank(message = "Username is required")
    @Size(min = 8, max = 25, message = "Username must be between 8 and 25 characters")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username must contain only letters, numbers, and underscores")
    private String userUsername;

    @Schema(description = "Phone number", example = "+6281234567890")
    @NotBlank(message = "Phone number is required")
    private String userPhoneNumber;

    @Schema(description = "Email address", format = "email", example = "john@example.com")
    @NotBlank(message = "Email is required")
    @Email(message = "Email is invalid")
    private String userEmail;

    @NotBlank(message = "Full is required")
    private String userFullName;

    @NotBlank(message = "Role is required")
    private String userRole;

    @NotNull(message = "Status is required")
    private Integer userStatus;

    @NotNull(message = "Is Admin is required")
    private Boolean userIsAdmin;

    @NotNull(message = "Department Name is required")
    private String userDepartmentName;

    @NotNull(message = "Office Location is required")
    private String userOfficeLocation;

    private String userAvatar;
}
