package com.example.New.Lotus.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.example.New.Lotus.Repository.UserRepository;
import com.example.New.Lotus.entity.User;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

@Component
public class SeedUserRunner implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public SeedUserRunner(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            User user = new User();
            user.setEmail("admin@example.com");
            user.setPasswordHash(passwordEncoder.encode("admin123"));
            user.setCreatedAt(Instant.now());
            userRepository.save(user);
        }
    }
}
