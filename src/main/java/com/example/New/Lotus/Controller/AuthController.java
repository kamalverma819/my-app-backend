package com.example.New.Lotus.Controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.New.Lotus.Model.AuthResponse;
import com.example.New.Lotus.Model.LoginRequest;
import com.example.New.Lotus.Model.VerifyOtpRequest;
import com.example.New.Lotus.Repository.UserRepository;
import com.example.New.Lotus.entity.User;
import com.example.New.Lotus.service.EmailService;
import com.example.New.Lotus.service.JwtService;
import com.example.New.Lotus.service.OtpService;

import jakarta.mail.MessagingException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final EmailService emailService;
    private final JwtService jwtService;

    public AuthController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          OtpService otpService,
                          EmailService emailService,
                          JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpService = otpService;
        this.emailService = emailService;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        if (request.getEmail() == null || request.getEmail().isBlank() ||
            request.getPassword() == null || request.getPassword().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email and password are required"));
        }
        User user = userRepository.findByEmail(request.getEmail().trim().toLowerCase()).orElse(null);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Invalid email or password"));
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            return ResponseEntity.status(401).body(Map.of("message", "Invalid email or password"));
        }
        String otp = otpService.generateAndStore(user.getEmail());
        try {
            emailService.sendOtpEmail(user.getEmail(), otp);
        } catch (MessagingException e) {
            String msg = (e.getMessage() != null && e.getMessage().contains("not configured"))
                ? e.getMessage()
                : "Failed to send OTP email";
            return ResponseEntity.status(500).body(Map.of("message", msg));
        }
        return ResponseEntity.ok(Map.of("message", "OTP sent to your email"));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@RequestBody VerifyOtpRequest request) {
        if (request.getEmail() == null || request.getEmail().isBlank() ||
            request.getOtp() == null || request.getOtp().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email and OTP are required"));
        }
        String email = request.getEmail().trim().toLowerCase();
        if (otpService.verify(email, request.getOtp().trim()).isEmpty()) {
            return ResponseEntity.status(401).body(Map.of("message", "Invalid or expired OTP"));
        }
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("message", "User not found"));
        }
        String token = jwtService.createToken(user);
        return ResponseEntity.ok(new AuthResponse(token, user.getId(), user.getEmail()));
    }
}
