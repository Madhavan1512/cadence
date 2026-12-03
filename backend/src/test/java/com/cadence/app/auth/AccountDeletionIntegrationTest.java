package com.cadence.app.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.cadence.app.users.AccountRole;
import com.cadence.app.users.AppUser;
import com.cadence.app.users.UserRepository;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccountDeletionIntegrationTest {
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired ObjectMapper mapper;

    @Test
    void deleteAccountCommitsAndLogsOutWithoutSessionDeadlock() throws Exception {
        String email = "del-test-" + UUID.randomUUID() + "@example.test";
        String rawPassword = "CadenceDelete!2026";
        AppUser user = new AppUser(email, "Delete Test", encoder.encode(rawPassword));
        user.setRole(AccountRole.CUSTOMER);
        user.setEmailVerifiedAt(Instant.now());
        users.saveAndFlush(user);

        CookieManager cookies = new CookieManager();
        HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
        String base = "http://localhost:" + port;

        HttpResponse<String> csrfRes = client.send(
            HttpRequest.newBuilder(URI.create(base + "/api/auth/csrf")).GET().build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, csrfRes.statusCode());
        String csrf = mapper.readTree(csrfRes.body()).path("token").asText();

        String loginJson = mapper.writeValueAsString(java.util.Map.of("email", email, "password", rawPassword));
        HttpResponse<String> loginRes = client.send(
            HttpRequest.newBuilder(URI.create(base + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", csrf)
                .POST(HttpRequest.BodyPublishers.ofString(loginJson))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, loginRes.statusCode());

        // Refresh CSRF token if rotated after session fixation protection
        HttpResponse<String> csrfAfterLogin = client.send(
            HttpRequest.newBuilder(URI.create(base + "/api/auth/csrf")).GET().build(),
            HttpResponse.BodyHandlers.ofString()
        );
        String csrf2 = mapper.readTree(csrfAfterLogin.body()).path("token").asText();

        String deleteJson = mapper.writeValueAsString(java.util.Map.of("password", rawPassword, "confirmDeletion", true));
        HttpResponse<String> delRes = client.send(
            HttpRequest.newBuilder(URI.create(base + "/api/auth/account"))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", csrf2)
                .method("DELETE", HttpRequest.BodyPublishers.ofString(deleteJson))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(204, delRes.statusCode());
        assertTrue(users.findByEmailNormalized(email).isEmpty());

        HttpResponse<String> healthRes = client.send(
            HttpRequest.newBuilder(URI.create(base + "/api/health")).GET().build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, healthRes.statusCode());
    }
}
