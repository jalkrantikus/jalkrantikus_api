package com.jalkrantikus.api.user.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
public final class ProfileDtos {
 private ProfileDtos(){}
 public record UpdateProfileRequest(@NotBlank @Size(max=60) String firstName,@NotBlank @Size(max=60) String lastName,@NotBlank @Size(max=100) String village,@NotBlank @Size(max=100) String taluka,@NotBlank @Size(max=100) String district,@NotBlank @Size(max=100) String state,@NotBlank @Pattern(regexp="^[1-9]\\d{5}$",message="Invalid pincode") String pincode){}
 public record ProfileResponse(boolean success,String message,UserResponse user){}
}
