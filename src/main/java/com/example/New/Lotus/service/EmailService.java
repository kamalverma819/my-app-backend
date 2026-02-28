package com.example.New.Lotus.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOtpEmail(String toEmail, String otp) throws MessagingException {
        if (fromEmail == null || fromEmail.isBlank() || mailPassword == null || mailPassword.isBlank()) {
            throw new MessagingException(
                "SMTP not configured. Set SPRING_MAIL_USERNAME and SPRING_MAIL_PASSWORD (use a Gmail App Password)."
            );
        }
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        String from = (fromEmail != null && !fromEmail.isBlank()) ? fromEmail : "noreply@example.com";
        helper.setFrom(from);
        helper.setTo(toEmail);
        helper.setSubject("Your login OTP");
        helper.setText(
            "Your one-time password is: " + otp + "\n\nThis OTP expires in 10 minutes.\n\nIf you did not request this, please ignore this email.",
            false
        );
        mailSender.send(message);
    }
}
