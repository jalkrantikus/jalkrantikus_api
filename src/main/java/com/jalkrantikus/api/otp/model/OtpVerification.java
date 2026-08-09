package com.jalkrantikus.api.otp.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("otp_verifications")
public class OtpVerification {
    @Id private String id;
    @Indexed private String mobileNumber;
    private String otpHash;
    @Indexed(expireAfter = "0s") private Instant expiresAt;
    private int attempts;
    private boolean verified;
    private Instant createdAt;
    public String getId(){return id;} public void setId(String v){id=v;}
    public String getMobileNumber(){return mobileNumber;} public void setMobileNumber(String v){mobileNumber=v;}
    public String getOtpHash(){return otpHash;} public void setOtpHash(String v){otpHash=v;}
    public Instant getExpiresAt(){return expiresAt;} public void setExpiresAt(Instant v){expiresAt=v;}
    public int getAttempts(){return attempts;} public void setAttempts(int v){attempts=v;}
    public boolean isVerified(){return verified;} public void setVerified(boolean v){verified=v;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
}
