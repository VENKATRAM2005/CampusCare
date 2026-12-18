package com.campuscare.security;

import com.campuscare.entity.User;
import com.campuscare.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class FirstLoginEnforcementFilter extends OncePerRequestFilter {

    private static final String CHANGE_PASSWORD_PATH = "/api/auth/change-password";
    private static final String LOGIN_PATH = "/api/auth/login";

    private final UserRepository userRepository;
    private final JsonAuthenticationEntryPoint jsonErrorWriter;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            filterChain.doFilter(request, response);
            return;
        }

        if (isAllowedDuringFirstLogin(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        User user = userRepository.findByLoginId(authentication.getName()).orElse(null);
        if (user != null && Boolean.TRUE.equals(user.getFirstLogin())) {
            jsonErrorWriter.writeError(
                    response,
                    HttpStatus.FORBIDDEN,
                    "Forbidden",
                    "Password change required on first login",
                    "PASSWORD_CHANGE_REQUIRED");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isAllowedDuringFirstLogin(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }

        if (CHANGE_PASSWORD_PATH.equals(path) && HttpMethod.PUT.matches(request.getMethod())) {
            return true;
        }

        return LOGIN_PATH.equals(path) && HttpMethod.POST.matches(request.getMethod());
    }
}
