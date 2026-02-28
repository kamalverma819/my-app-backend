package com.example.New.Lotus.Model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private String token;
    private UserResponse user;

    public AuthResponse(String token, String id, String email) {
        this.token = token;
        this.user = new UserResponse(id, email);
    }
}
