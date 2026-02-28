package com.example.New.Lotus.service;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final String RESEND_API_URL = "https://api.resend.com/emails";

    private final JavaMailSender mailSender;
    private final RestTemplate resendRestTemplate;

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
            @Qualifier("resendRestTemplate") RestTemplate resendRestTemplate) {
        this.mailSender = mailSender;
        this.resendRestTemplate = resendRestTemplate;
    }

    public void sendOtpEmail(String toEmail, String otp) throws MessagingException {
        if (resendApiKey != null && !resendApiKey.isBlank()) {
            log.info("EmailService: sending OTP via Resend to to={}", toEmail);
            sendViaResend(toEmail, otp);
            log.debug("EmailService: Resend OTP sent successfully to={}", toEmail);
            return;
        }
        log.info("EmailService: sending OTP via SMTP to to={}", toEmail);
        sendViaSmtp(toEmail, otp);
        log.debug("EmailService: SMTP OTP sent successfully to={}", toEmail);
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
            try {
                ResponseEntity<String> response = resendRestTemplate.postForEntity(RESEND_API_URL, request, String.class);
                if (!response.getStatusCode().is2xxSuccessful()) {
                    throw new MessagingException("Resend API error: " + response.getStatusCode());
                }
            } catch (org.springframework.web.client.HttpClientErrorException e) {
                String resendBody = e.getResponseBodyAsString();
                if (e.getStatusCode().value() == 403 && resendBody != null && resendBody.contains("validation_error")) {
                    log.warn("EmailService Resend: 403 validation_error to={} - verify domain at resend.com/domains", toEmail);
                    throw new MessagingException(
                            "Resend: You can only send test emails to your Resend account email. To send to any address, verify a domain at resend.com/domains and set RESEND_FROM to an email on that domain.");
                }
                log.error("EmailService Resend: API error to={} status={} body={}", toEmail, e.getStatusCode(), resendBody);
                throw new MessagingException("Resend API error: " + e.getStatusCode() + (resendBody != null ? " - " + resendBody : ""));
            }
        } catch (MessagingException e) {
            throw e;
        } catch (Exception e) {
            log.error("EmailService Resend: failed to send to={} error={}", toEmail, e.getMessage(), e);
            throw new MessagingException(
                    e.getMessage() != null ? e.getMessage() : "Failed to send email via Resend");
        }
    }

    private void sendViaSmtp(String toEmail, String otp) throws MessagingException {
        if (mailSender == null || fromEmail == null || fromEmail.isBlank()
                || mailPassword == null || mailPassword.isBlank()) {
            log.error("EmailService SMTP: not configured (missing mailSender/username/password)");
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
