package com.example.New.Lotus.config;

import java.io.IOException;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.New.Lotus.Repository.UserRepository;
import com.example.New.Lotus.entity.User;
import com.example.New.Lotus.service.JwtService;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String method = request.getMethod();
        String path = request.getRequestURI();
        String authHeader = request.getHeader("Authorization");

        if (log.isDebugEnabled()) {
            log.debug("JWT filter: {} {} | Authorization present: {}", method, path, authHeader != null);
        }

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            if (authHeader != null && !authHeader.startsWith("Bearer ") && path.startsWith("/api/") && !path.startsWith("/api/auth/")) {
                log.warn("JWT filter: {} {} | Invalid Authorization format (expected Bearer token)", method, path);
            }
            filterChain.doFilter(request, response);
            return;
        }
        String token = authHeader.substring(7);
        try {
            String userId = jwtService.getUserIdFromToken(token);
            Optional<User> userOpt = userRepository.findById(userId);
            if (userOpt.isPresent() && SecurityContextHolder.getContext().getAuthentication() == null) {
                User user = userOpt.get();
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(user, null, java.util.Collections.emptyList());
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
                log.debug("JWT filter: {} {} | Authenticated userId={} email={}", method, path, userId, user.getEmail());
            } else if (userOpt.isEmpty()) {
                log.warn("JWT filter: {} {} | User not found for userId={}", method, path, userId);
            }
        } catch (ExpiredJwtException e) {
            log.warn("JWT filter: {} {} | Token expired", method, path);
        } catch (SignatureException e) {
            log.warn("JWT filter: {} {} | Invalid token signature", method, path);
        } catch (Exception e) {
            log.warn("JWT filter: {} {} | Token error: {}", method, path, e.getMessage());
        }
        filterChain.doFilter(request, response);
    }
}
