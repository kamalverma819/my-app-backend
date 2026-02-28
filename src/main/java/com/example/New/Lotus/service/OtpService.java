package com.example.New.Lotus.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.New.Lotus.Repository.OtpVerificationRepository;
import com.example.New.Lotus.entity.OtpVerification;

@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final int OTP_LENGTH = 6;
    private static final int OTP_EXPIRE_MINUTES = 10;

    private final OtpVerificationRepository otpRepository;

    public OtpService(OtpVerificationRepository otpRepository) {
        this.otpRepository = otpRepository;
    }

    public String generateAndStore(String email) {
        String otp = String.valueOf(new SecureRandom().nextInt(900000) + 100000);
        Instant expiresAt = Instant.now().plusSeconds(OTP_EXPIRE_MINUTES * 60L);

        otpRepository.deleteByEmail(email);

        OtpVerification record = new OtpVerification();
        record.setEmail(email);
        record.setOtp(otp);
        record.setExpiresAt(expiresAt);
        otpRepository.save(record);
        log.debug("OtpService: generated OTP (length={}) for email={} expiresAt={}", OTP_LENGTH, email, expiresAt);
        return otp;
    }

    public Optional<OtpVerification> verify(String email, String otp) {
        Optional<OtpVerification> found = otpRepository.findByEmailAndOtp(email, otp);
        if (found.isEmpty()) {
            log.debug("OtpService: verify failed - no match email={}", email);
            return Optional.empty();
        }
        OtpVerification record = found.get();
        if (record.getExpiresAt().isBefore(Instant.now())) {
            log.debug("OtpService: verify failed - expired email={}", email);
            otpRepository.delete(record);
            return Optional.empty();
        }
        otpRepository.delete(record);
        log.debug("OtpService: verify success email={}", email);
        return Optional.of(record);
    }
}
