package com.laawe.purchasing.auth.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {

    @Schema(description = "Username, email or phone number", example = "johndoe")
    @NotBlank(message = "Username/Email/Phone Number tidak boleh kosong")
    private String identifier;

    @Schema(description = "User password", format = "password", example = "Secret123!")
    @NotBlank(message = "Password tidak boleh kosong")
    private String password;
}
