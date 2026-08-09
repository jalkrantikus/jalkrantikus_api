package com.jalkrantikus.api.user.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("users")
public class User {
    @Id private String id;
    @Indexed(unique = true) private String mobileNumber;
    private String firstName, lastName, village, taluka, district, state, pincode;
    private boolean profileCompleted;
    private boolean active = true;
    private Instant createdAt, updatedAt, lastLoginAt;
    public String getId() { return id; } public void setId(String v) { id=v; }
    public String getMobileNumber(){return mobileNumber;} public void setMobileNumber(String v){mobileNumber=v;}
    public String getFirstName(){return firstName;} public void setFirstName(String v){firstName=v;}
    public String getLastName(){return lastName;} public void setLastName(String v){lastName=v;}
    public String getVillage(){return village;} public void setVillage(String v){village=v;}
    public String getTaluka(){return taluka;} public void setTaluka(String v){taluka=v;}
    public String getDistrict(){return district;} public void setDistrict(String v){district=v;}
    public String getState(){return state;} public void setState(String v){state=v;}
    public String getPincode(){return pincode;} public void setPincode(String v){pincode=v;}
    public boolean isProfileCompleted(){return profileCompleted;} public void setProfileCompleted(boolean v){profileCompleted=v;}
    public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
    public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant v){updatedAt=v;}
    public Instant getLastLoginAt(){return lastLoginAt;} public void setLastLoginAt(Instant v){lastLoginAt=v;}
}
