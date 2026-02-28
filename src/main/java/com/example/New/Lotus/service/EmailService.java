package com.example.New.Lotus.service;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Service
public class EmailService {

    private static final String RESEND_API_URL = "https://api.resend.com/emails";

    private final JavaMailSender mailSender;
    private final RestTemplate restTemplate;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${RESEND_API_KEY:}")
    private String resendApiKey;

    @Value("${RESEND_FROM:onboarding@resend.dev}")
    private String resendFrom;

    public EmailService(
            @Autowired(required = false) JavaMailSender mailSender,
            RestTemplate restTemplate) {
        this.mailSender = mailSender;
        this.restTemplate = restTemplate;
    }

    public void sendOtpEmail(String toEmail, String otp) throws MessagingException {
        if (resendApiKey != null && !resendApiKey.isBlank()) {
            sendViaResend(toEmail, otp);
            return;
        }
        sendViaSmtp(toEmail, otp);
    }

    private void sendViaResend(String toEmail, String otp) throws MessagingException {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(resendApiKey.trim());

            String text = "Your one-time password is: " + otp
                    + "\n\nThis OTP expires in 10 minutes.\n\nIf you did not request this, please ignore this email.";
            Map<String, Object> body = Map.of(
                    "from", resendFrom,
                    "to", List.of(toEmail),
                    "subject", "Your login OTP",
                    "text", text);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(RESEND_API_URL, request, String.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new MessagingException("Resend API error: " + response.getStatusCode());
            }
        } catch (Exception e) {
            throw new MessagingException(
                    e.getMessage() != null ? e.getMessage() : "Failed to send email via Resend");
        }
    }

    private void sendViaSmtp(String toEmail, String otp) throws MessagingException {
        if (mailSender == null || fromEmail == null || fromEmail.isBlank()
                || mailPassword == null || mailPassword.isBlank()) {
            throw new MessagingException(
                    "Email not configured. Set RESEND_API_KEY (for Render) or SPRING_MAIL_USERNAME and SPRING_MAIL_PASSWORD (Gmail SMTP).");
        }
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        String from = fromEmail != null && !fromEmail.isBlank() ? fromEmail : "noreply@example.com";
        helper.setFrom(from);
        helper.setTo(toEmail);
        helper.setSubject("Your login OTP");
        helper.setText(
                "Your one-time password is: " + otp
                        + "\n\nThis OTP expires in 10 minutes.\n\nIf you did not request this, please ignore this email.",
                false);
        mailSender.send(message);
    }
}
