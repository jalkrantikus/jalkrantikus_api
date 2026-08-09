package com.jalkrantikus.api.user.repository;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.jalkrantikus.api.user.model.User;
public interface UserRepository extends MongoRepository<User,String> { Optional<User> findByMobileNumber(String mobileNumber); }
