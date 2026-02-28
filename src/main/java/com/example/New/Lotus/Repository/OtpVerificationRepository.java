package com.example.New.Lotus.Repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.New.Lotus.entity.OtpVerification;

public interface OtpVerificationRepository extends MongoRepository<OtpVerification, String> {
    Optional<OtpVerification> findByEmailAndOtp(String email, String otp);
    void deleteByEmail(String email);
}
