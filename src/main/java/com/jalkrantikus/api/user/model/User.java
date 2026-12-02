package com.jalkrantikus.api.user.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 36)
    private String id;

    @Column(nullable = false, unique = true, length = 10)
    private String mobileNumber;

    private String firstName;
    private String lastName;
    private String village;
    private String taluka;
    private String district;
    private String state;

    @Column(length = 6)
    private String pincode;

    @Column(nullable = false)
    private boolean profileCompleted;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private Instant createdAt;
    private Instant updatedAt;
    private Instant lastLoginAt;

    public String getId() { return id; }
    public void setId(String v) { id = v; }
    public String getMobileNumber() { return mobileNumber; }
    public void setMobileNumber(String v) { mobileNumber = v; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String v) { firstName = v; }
    public String getLastName() { return lastName; }
    public void setLastName(String v) { lastName = v; }
    public String getVillage() { return village; }
    public void setVillage(String v) { village = v; }
    public String getTaluka() { return taluka; }
    public void setTaluka(String v) { taluka = v; }
    public String getDistrict() { return district; }
    public void setDistrict(String v) { district = v; }
    public String getState() { return state; }
    public void setState(String v) { state = v; }
    public String getPincode() { return pincode; }
    public void setPincode(String v) { pincode = v; }
    public boolean isProfileCompleted() { return profileCompleted; }
    public void setProfileCompleted(boolean v) { profileCompleted = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant v) { createdAt = v; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant v) { updatedAt = v; }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(Instant v) { lastLoginAt = v; }
}
