package com.example.New.Lotus.Repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.New.Lotus.entity.User;

public interface UserRepository extends MongoRepository<User, String> {
    Optional<User> findByEmail(String email);
}
