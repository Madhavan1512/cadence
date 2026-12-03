package com.cadence.app.auth;

import com.cadence.app.billing.PlanEntitlements;
import com.cadence.app.devices.DeviceSessionService;
import com.cadence.app.subscriptions.SubscriptionRecord;
import com.cadence.app.subscriptions.SubscriptionRepository;
import com.cadence.app.users.AccountRole;
import com.cadence.app.users.AppUser;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SessionEstablishmentHelper {
    private final DeviceSessionService devices;
    private final SubscriptionRepository subscriptions;
    private final SecurityContextRepository contexts;

    public SessionEstablishmentHelper(DeviceSessionService devices, SubscriptionRepository subscriptions, SecurityContextRepository contexts) {
        this.devices = devices;
        this.subscriptions = subscriptions;
        this.contexts = contexts;
    }

    public Map<String, Object> establish(AppUser user, Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        request.getSession(true);
        request.changeSessionId();
        String deviceToken = cookieValue(request, "CADENCE_DEVICE");
        int maxDevices = 20;
        if (user.getRole() == AccountRole.CUSTOMER) {
            SubscriptionRecord sub = subscriptions.findFirstByUserIdOrderByCreatedAtDesc(user.getId()).orElse(null);
            maxDevices = sub == null ? 1 : (Integer) PlanEntitlements.forPlan(sub.getPlan(), sub.getStatus()).get("maxActiveDevices");
        }
        try {
            devices.register(user.getId(), deviceToken, request.getSession().getId(), request.getHeader("User-Agent"), maxDevices);
        } catch (DeviceSessionService.DeviceLimitException limit) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, limit.getMessage());
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return userSummary(user);
    }

    public static Map<String, Object> userSummary(AppUser user) {
        return Map.of(
            "id", user.getId(),
            "name", user.getDisplayName(),
            "email", user.getEmail(),
            "role", user.getRole().name(),
            "mfaEnabled", user.isMfaEnabled(),
            "mfaSetupRequired", user.getRole() != AccountRole.CUSTOMER && !user.isMfaEnabled()
        );
    }

    public static String cookieValue(HttpServletRequest request, String name) {
        if (request.getCookies() == null) return null;
        for (Cookie c : request.getCookies()) {
            if (name.equals(c.getName())) return c.getValue();
        }
        return null;
    }
}
