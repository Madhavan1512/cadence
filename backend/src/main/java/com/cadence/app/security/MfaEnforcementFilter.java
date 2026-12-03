package com.cadence.app.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Optional production gate: privileged sessions without TOTP can only enrol, inspect their profile, or sign out. */
public class MfaEnforcementFilter extends OncePerRequestFilter {
    private final MfaService mfa;
    private final boolean required;
    public MfaEnforcementFilter(MfaService mfa, boolean required) { this.mfa = mfa; this.required = required; }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (required && request.getRequestURI().startsWith("/api/") && auth != null && auth.isAuthenticated() &&
            (auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_SUPPORT".equals(a.getAuthority()))) &&
            !mfa.isEnabled(auth.getName()) && !allowedForEnrollment(request.getRequestURI())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Authenticator setup is required before using privileged features.");
            return;
        }
        chain.doFilter(request, response);
    }
    private boolean allowedForEnrollment(String path) {
        return path.startsWith("/api/auth/mfa/") || path.equals("/api/auth/me") || path.equals("/api/auth/logout") || path.equals("/api/auth/csrf");
    }
}
