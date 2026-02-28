package com.example.New.Lotus.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.Data;

@Document(collection = "otp_verifications")
@Data
public class OtpVerification {
    @Id
    private String id;
    @Indexed
    private String email;
    private String otp;
    private java.time.Instant expiresAt;
}
