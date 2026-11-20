package com.jalkrantikus.api.user.repository;

import java.util.Optional;

import com.jalkrantikus.api.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, String> {
    Optional<User> findByMobileNumber(String mobileNumber);
}
