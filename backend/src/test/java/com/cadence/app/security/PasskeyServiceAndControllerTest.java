package com.cadence.app.security;

import static org.junit.jupiter.api.Assertions.*;

import com.cadence.app.users.AccountRole;
import com.cadence.app.users.AppUser;
import com.cadence.app.users.UserRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class PasskeyServiceAndControllerTest {
    @Autowired PasskeyController controller;
    @Autowired PasskeyService service;
    @Autowired UserRepository users;

    @Test
    @Transactional
    void generatesWebAuthnRegistrationAndLoginOptionsAndEnforcesAuth() {
        assertThrows(ResponseStatusException.class, () -> controller.list(null));

        String email = "passkey-" + UUID.randomUUID() + "@example.test";
        AppUser user = new AppUser(email, "Passkey Tester", "not-a-login-password");
        user.setRole(AccountRole.CUSTOMER);
        user.setEmailVerifiedAt(Instant.now());
        users.saveAndFlush(user);

        Authentication auth = new UsernamePasswordAuthenticationToken(email, null, user.getAuthorities());
        assertTrue(controller.list(auth).isEmpty());

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("127.0.0.1");
        var regOpts = controller.registerOptions(auth, req);
        assertNotNull(regOpts.get("challengeToken"));
        assertTrue(regOpts.get("options") instanceof java.util.Map<?, ?>);

        var loginOpts = controller.loginOptions(java.util.Map.of("email", email), req);
        assertNotNull(loginOpts.get("challengeToken"));
        assertTrue(loginOpts.get("options") instanceof java.util.Map<?, ?>);

        // Single-use / invalid challenge verification rejects malformed/invalid responses cleanly.
        String token = (String) regOpts.get("challengeToken");
        assertThrows(IllegalArgumentException.class, () -> service.verifyRegistration(user, token, "{}"));
        assertThrows(IllegalArgumentException.class, () -> service.verifyRegistration(user, token, "{}"));
    }
}
