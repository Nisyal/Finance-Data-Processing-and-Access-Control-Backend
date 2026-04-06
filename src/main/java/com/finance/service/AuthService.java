package com.finance.service;

import com.finance.dto.LoginRequest;
import com.finance.dto.RegisterRequest;
import com.finance.model.User;
import com.finance.repository.UserRepository;
import com.finance.security.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final AuthenticationManager authenticationManager;

    public Map<String, Object> register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already registered");
        }

        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail().toLowerCase())
                .password(passwordEncoder.encode(request.getPassword()))
                .role("viewer") // default role
                .status("active")
                .build();

        // If it's the first user, make them admin (like the original Node app)
        if (userRepository.count() == 0) {
            user.setRole("admin");
        }

        userRepository.save(user);

        String token = jwtUtils.generateTokenFromId(user.getId());
        return buildAuthResponse(user, token);
    }

    public Map<String, Object> login(LoginRequest request) {
        try {
            User user = userRepository.findByEmail(request.getEmail().toLowerCase())
                    .orElseThrow(() -> new RuntimeException("Invalid credentials"));

            if ("suspended".equals(user.getStatus())) {
                throw new RuntimeException("Account has been suspended. Contact an administrator.");
            }

            // Authenticate utilizing Spring Security
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(user.getId(), request.getPassword())
            );

            String token = jwtUtils.generateTokenFromId(user.getId());
            return buildAuthResponse(user, token);
        } catch (AuthenticationException e) {
            throw new RuntimeException("Invalid credentials");
        }
    }

    public Map<String, Object> getMe(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        
        Map<String, Object> data = new HashMap<>();
        data.put("_id", user.getId());
        data.put("name", user.getName());
        data.put("email", user.getEmail());
        data.put("role", user.getRole());
        data.put("status", user.getStatus());
        data.put("createdAt", user.getCreatedAt());
        
        response.put("data", data);
        return response;
    }

    private Map<String, Object> buildAuthResponse(User user, String token) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("_id", user.getId());
        userMap.put("name", user.getName());
        userMap.put("email", user.getEmail());
        userMap.put("role", user.getRole());
        userMap.put("status", user.getStatus());
        
        data.put("user", userMap);
        response.put("data", data);
        
        return response;
    }
}
