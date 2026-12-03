package com.cadence.app.devices;

import com.cadence.app.users.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class DeviceSessionFilter extends OncePerRequestFilter {
    private final DeviceSessionService devices; private final UserRepository users;
    public DeviceSessionFilter(DeviceSessionService devices,UserRepository users){this.devices=devices;this.users=users;}
    @Override protected boolean shouldNotFilter(HttpServletRequest request){String path=request.getRequestURI();return !path.startsWith("/api/")||path.startsWith("/api/auth/csrf")||path.startsWith("/api/auth/login")||path.startsWith("/api/auth/passkeys/login")||path.startsWith("/api/auth/register")||path.startsWith("/api/auth/verify-email")||path.startsWith("/api/auth/resend-verification")||path.startsWith("/api/auth/forgot-password")||path.startsWith("/api/auth/reset-password")||path.startsWith("/api/auth/device-reset")||path.startsWith("/api/webhooks/")||path.startsWith("/api/health");}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException{
        Authentication auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth!=null&&auth.isAuthenticated()&&!"anonymousUser".equals(auth.getPrincipal())){
            Optional<AppUser> user=users.findByEmailNormalized(auth.getName());
            HttpSession session=request.getSession(false);String token=cookie(request,"CADENCE_DEVICE");
            if(user.isPresent()&&(session==null||!devices.authorizeAndTouch(user.get().getId(),token,session.getId()))){
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);response.setContentType("application/json");response.getWriter().write("{\"error\":\"This device session is no longer active. Please sign in again.\"}");return;
            }
        }
        chain.doFilter(request,response);
    }
    private String cookie(HttpServletRequest request,String name){if(request.getCookies()==null)return null;for(Cookie c:request.getCookies())if(name.equals(c.getName()))return c.getValue();return null;}
}
