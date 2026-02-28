package com.example.New.Lotus.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.example.New.Lotus.Repository.OtpVerificationRepository;
import com.example.New.Lotus.entity.OtpVerification;

@Service
public class OtpService {

    private static final int OTP_LENGTH = 6;
    private static final int OTP_EXPIRE_MINUTES = 10;

    private final OtpVerificationRepository otpRepository;

    public OtpService(OtpVerificationRepository otpRepository) {
        this.otpRepository = otpRepository;
    }

    public String generateAndStore(String email) {
        String otp = String.valueOf(new SecureRandom().nextInt(900000) + 100000);
        Instant expiresAt = Instant.now().plusSeconds(OTP_EXPIRE_MINUTES * 60L);

        // Remove any existing OTP for this email
        otpRepository.deleteByEmail(email);

        OtpVerification record = new OtpVerification();
        record.setEmail(email);
        record.setOtp(otp);
        record.setExpiresAt(expiresAt);
        otpRepository.save(record);

        return otp;
    }

    public Optional<OtpVerification> verify(String email, String otp) {
        Optional<OtpVerification> found = otpRepository.findByEmailAndOtp(email, otp);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        OtpVerification record = found.get();
        if (record.getExpiresAt().isBefore(Instant.now())) {
            otpRepository.delete(record);
            return Optional.empty();
        }
        otpRepository.delete(record);
        return Optional.of(record);
    }
}
