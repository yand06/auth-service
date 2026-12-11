package com.laawe.purchasing.auth.controller;

import com.laawe.purchasing.auth.model.request.ChangePasswordRequest;
import com.laawe.purchasing.auth.model.request.UserRegisterRequest;
import com.laawe.purchasing.auth.model.response.GenericApiResponse;
import com.laawe.purchasing.auth.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.laawe.purchasing.auth.config.constant.AppConstant.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(BASE_API_URL)
@Tag(name = "Admin User", description = "User profile and administration endpoints")
@SecurityRequirement(name = "bearerAuth")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping(PROFILE_API)
    @Operation(summary = "Get current profile", description = "Return the profile of the logged-in user.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile returned"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<GenericApiResponse<?>> getProfile(
            @Parameter(description = "Filled by the API gateway, not by the user", hidden = true)
            @RequestHeader(name = HEADER_X_USER_ID) String loggedInUserIdf
    ) {
        return ResponseEntity.ok(adminUserService.getProfile(loggedInUserIdf));
    }

    @PostMapping(REGISTER_API)
    @Operation(summary = "Register user", description = "Create a new user. Admin only.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User registered"),
            @ApiResponse(responseCode = "400", description = "Invalid payload"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<GenericApiResponse<?>> getRegister(
            @Valid @RequestBody UserRegisterRequest request,
            @Parameter(description = "Filled by the API gateway, not by the user", hidden = true)
            @RequestHeader(name = HEADER_X_USER_ID) String loggedInUserIdf
    ) {
        return ResponseEntity.ok(adminUserService.getRegister(request, loggedInUserIdf));
    }

    @PatchMapping(CHANGE_PASSWORD_API)
    @Operation(summary = "Change password", description = "Change the password of the logged-in user.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password changed"),
            @ApiResponse(responseCode = "400", description = "Invalid payload"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<GenericApiResponse<?>> changePassword(
            @Valid @RequestBody ChangePasswordRequest changePasswordRequest,
            @Parameter(description = "Filled by the API gateway, not by the user", hidden = true)
            @RequestHeader(name = HEADER_X_USER_ID) String loggedInUserIdf
    ) {
        return ResponseEntity.ok(adminUserService.changePassword(changePasswordRequest, loggedInUserIdf));
    }


    @GetMapping(ALL_USERS_API)
    @Operation(summary = "List users", description = "Return a paginated list of users.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Users returned"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<GenericApiResponse<?>> getAllUsers(
            @Parameter(description = "Filled by the API gateway, not by the user", hidden = true)
            @RequestHeader(name = HEADER_X_USER_ID) String loggedInUserIdf,
            @Parameter(description = "Page number, starting at 1")
            @RequestParam(defaultValue = DEFAULT_PAGE) int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = DEFAULT_SIZE) int size
    ) {
        return ResponseEntity.ok(adminUserService.getAllUsers(loggedInUserIdf, page, size));
    }

}
