package com.jalkrantikus.api.user.service;

import java.time.Clock;

import com.jalkrantikus.api.exception.ApiException;
import com.jalkrantikus.api.user.dto.ProfileDtos.UpdateProfileRequest;
import com.jalkrantikus.api.user.dto.UserResponse;
import com.jalkrantikus.api.user.model.User;
import com.jalkrantikus.api.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    private final UserRepository users;
    private final Clock clock;

    public UserService(UserRepository u, Clock c) {
        users = u;
        clock = c;
    }

    private User require(String id) {
        return users.findById(id).filter(User::isActive).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public UserResponse current(String id) {
        return UserResponse.from(require(id));
    }

    public UserResponse update(String id, UpdateProfileRequest r) {
        User u = require(id);
        u.setFirstName(clean(r.firstName()));
        u.setLastName(clean(r.lastName()));
        u.setVillage(clean(r.village()));
        u.setTaluka(clean(r.taluka()));
        u.setDistrict(clean(r.district()));
        u.setState(clean(r.state()));
        u.setPincode(r.pincode());
        u.setProfileCompleted(true);
        u.setUpdatedAt(clock.instant());
        return UserResponse.from(users.save(u));
    }

    private String clean(String value) {
        return value.trim().replaceAll("\\s+", " ");
    }
}
