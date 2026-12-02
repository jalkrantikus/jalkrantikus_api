package com.jalkrantikus.api.user.controller;
import com.jalkrantikus.api.user.dto.ProfileDtos.ProfileResponse; import com.jalkrantikus.api.user.dto.ProfileDtos.UpdateProfileRequest; import com.jalkrantikus.api.user.dto.UserResponse; import com.jalkrantikus.api.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation; import io.swagger.v3.oas.annotations.responses.ApiResponse; import io.swagger.v3.oas.annotations.security.SecurityRequirement; import jakarta.validation.Valid; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/users") @SecurityRequirement(name="bearerAuth") public class UserController {
 private final UserService users;public UserController(UserService u){users=u;}
 @Operation(summary="Get current user's profile",responses={@ApiResponse(responseCode="200"),@ApiResponse(responseCode="401",description="Missing or invalid JWT"),@ApiResponse(responseCode="404",description="User not found")})
 @GetMapping("/me") public ProfileResponse me(Authentication a){return new ProfileResponse(true,null,users.current(a.getName()));}
 @Operation(summary="Complete or update current user's profile",responses={@ApiResponse(responseCode="200"),@ApiResponse(responseCode="400",description="Validation error"),@ApiResponse(responseCode="401",description="Missing or invalid JWT")})
 @PutMapping("/me/profile") public ProfileResponse update(Authentication a,@Valid @RequestBody UpdateProfileRequest request){return new ProfileResponse(true,"Profile updated successfully",users.update(a.getName(),request));}
}
