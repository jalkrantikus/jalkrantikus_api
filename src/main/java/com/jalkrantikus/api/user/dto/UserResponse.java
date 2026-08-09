package com.jalkrantikus.api.user.dto;
import com.jalkrantikus.api.user.model.User;
public record UserResponse(String id,String mobileNumber,String firstName,String lastName,String village,String taluka,String district,String state,String pincode,boolean profileCompleted) {
    public static UserResponse from(User u){return new UserResponse(u.getId(),u.getMobileNumber(),u.getFirstName(),u.getLastName(),u.getVillage(),u.getTaluka(),u.getDistrict(),u.getState(),u.getPincode(),u.isProfileCompleted());}
}
