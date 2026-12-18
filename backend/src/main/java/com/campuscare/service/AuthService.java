package com.campuscare.service;

import com.campuscare.dto.ChangePasswordRequest;
import com.campuscare.dto.ChangePasswordResponse;
import com.campuscare.dto.LoginRequest;
import com.campuscare.dto.LoginResponse;
import com.campuscare.dto.RegisterRequest;
import com.campuscare.dto.UserLookupResponse;
import com.campuscare.entity.Role;
import com.campuscare.entity.User;
import com.campuscare.exception.BadRequestException;
import com.campuscare.exception.ConflictException;
import com.campuscare.exception.UnauthorizedException;
import com.campuscare.repository.UserRepository;
import com.campuscare.security.JwtService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Map<Role, Integer> ROLE_RANK = Map.of(
            Role.STUDENT, 1,
            Role.MENTOR, 2,
            Role.HOD, 3,
            Role.ADMIN, 4
    );

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public void register(RegisterRequest request) {
        String callerLoginId = resolveAuthenticatedLoginId();
        User caller = userRepository.findByLoginId(callerLoginId)
                .orElseThrow(() -> new UnauthorizedException("Authentication required"));

        if (ROLE_RANK.getOrDefault(caller.getRole(), 0)
                < ROLE_RANK.getOrDefault(request.getRole(), Integer.MAX_VALUE)) {
            throw new AccessDeniedException("Cannot create a user with a higher role than your own");
        }

        String loginId = request.getLoginId().trim();
        String email = request.getEmail().trim();

        if (userRepository.existsByLoginId(loginId)) {
            throw new ConflictException("loginId already exists");
        }

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already exists");
        }

        User user = User.builder()
                .loginId(loginId)
                .name(request.getName().trim())
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .department(request.getDepartment())
                .year(request.getYear())
                .firstLogin(true)
                .enabled(true)
                .build();

        userRepository.save(user);
    }

    public LoginResponse login(LoginRequest request) {
        String loginId = request.getLoginId().trim();

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        loginId,
                        request.getPassword())
        );

        User user = userRepository.findByLoginId(loginId)
                .orElseThrow(() -> new UnauthorizedException("Invalid loginId or password"));

        String token = jwtService.generateToken(
                org.springframework.security.core.userdetails.User
                        .withUsername(user.getLoginId())
                        .password(user.getPassword())
                        .roles(user.getRole().name())
                        .build());

        return LoginResponse.builder()
                .token(token)
                .loginId(user.getLoginId())
                .name(user.getName())
                .role(user.getRole())
                .department(user.getDepartment())
                .year(user.getYear())
                .firstLogin(user.getFirstLogin())
                .build();
    }

    public ChangePasswordResponse changePassword(ChangePasswordRequest request) {
        String loginId = resolveAuthenticatedLoginId();

        if (request.getLoginId() != null
                && !request.getLoginId().isBlank()
                && !request.getLoginId().trim().equals(loginId)) {
            throw new AccessDeniedException("Cannot change another user's password");
        }

        User user = userRepository.findByLoginId(loginId)
                .orElseThrow(() -> new UnauthorizedException("Authentication required"));

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BadRequestException("Old password is incorrect");
        }

        if (request.getOldPassword().equals(request.getNewPassword())) {
            throw new BadRequestException("New password must be different from old password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setFirstLogin(false);
        userRepository.save(user);

        return ChangePasswordResponse.builder()
                .message("Password changed successfully")
                .firstLogin(false)
                .build();
    }

    private String resolveAuthenticatedLoginId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new UnauthorizedException("Authentication required");
        }

        return authentication.getName();
    }

    public UserLookupResponse findByLoginId(String loginId) {
        if (loginId == null || loginId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "loginId cannot be blank");
        }

        return userRepository.findByLoginId(loginId.trim())
                .map(this::toUserLookupResponse)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
    }

    private UserLookupResponse toUserLookupResponse(User user) {
        return UserLookupResponse.builder()
                .name(user.getName())
                .department(user.getDepartment())
                .year(user.getYear())
                .role(user.getRole())
                .build();
    }
}
