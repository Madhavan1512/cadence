package com.cadence.app.admin;

import static org.junit.jupiter.api.Assertions.*;

import com.cadence.app.support.SupportController;
import com.cadence.app.support.TicketController;
import com.cadence.app.users.AccountRole;
import com.cadence.app.users.AppUser;
import com.cadence.app.users.UserRepository;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class AdminAndSupportIntegrationTest {
    @Autowired AdminController admin;
    @Autowired SupportController support;
    @Autowired TicketController tickets;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void adminCanDisableCustomerAndSupportCanClaimUnassignedTickets() {
        AppUser adminUser = createUser("admin-" + UUID.randomUUID() + "@example.test", AccountRole.ADMIN);
        AppUser supportUser = createUser("support-" + UUID.randomUUID() + "@example.test", AccountRole.SUPPORT);
        AppUser customerUser = createUser("cust-" + UUID.randomUUID() + "@example.test", AccountRole.CUSTOMER);

        Authentication adminAuth = authFor(adminUser);
        Authentication supportAuth = authFor(supportUser);
        Authentication customerAuth = authFor(customerUser);

        SecurityContextHolder.getContext().setAuthentication(customerAuth);
        var created = tickets.create(new TicketController.TicketRequest("Need planner help"), customerAuth);
        UUID ticketId = (UUID) created.get("id");

        // Customer cannot call Admin or Support endpoints (@PreAuthorize enforcement)
        assertThrows(AccessDeniedException.class, () -> admin.overview());
        assertThrows(AccessDeniedException.class, () -> support.unassigned());

        SecurityContextHolder.getContext().setAuthentication(supportAuth);
        assertTrue(support.unassigned().stream().anyMatch(row -> ticketId.equals(row.get("id"))));
        support.claim(ticketId, supportAuth);
        assertTrue(support.assigned(supportAuth).stream().anyMatch(row -> ticketId.equals(row.get("id"))));
        assertThrows(AccessDeniedException.class, () -> admin.overview());

        // Admin can unassign a ticket cleanly with blank supportUserId
        SecurityContextHolder.getContext().setAuthentication(adminAuth);
        admin.assignTicket(ticketId, Map.of("supportUserId", ""), adminAuth);

        SecurityContextHolder.getContext().setAuthentication(supportAuth);
        assertFalse(support.assigned(supportAuth).stream().anyMatch(row -> ticketId.equals(row.get("id"))));

        // Admin cannot disable self, can disable customer, and can re-enable customer
        SecurityContextHolder.getContext().setAuthentication(adminAuth);
        assertThrows(IllegalArgumentException.class, () -> admin.setUserStatus(adminUser.getId(), Map.of("disabled", true), adminAuth));
        var disabled = admin.setUserStatus(customerUser.getId(), Map.of("disabled", true), adminAuth);
        assertEquals(true, disabled.get("disabled"));
        assertFalse(users.findById(customerUser.getId()).orElseThrow().isAccountNonLocked());

        var enabled = admin.setUserStatus(customerUser.getId(), Map.of("disabled", false), adminAuth);
        assertEquals(false, enabled.get("disabled"));
        assertTrue(users.findById(customerUser.getId()).orElseThrow().isAccountNonLocked());

        // Another customer cannot read the ticket conversation
        AppUser otherCustomer = createUser("other-" + UUID.randomUUID() + "@example.test", AccountRole.CUSTOMER);
        Authentication otherAuth = authFor(otherCustomer);
        SecurityContextHolder.getContext().setAuthentication(otherAuth);
        assertThrows(ResponseStatusException.class, () -> tickets.messages(ticketId, otherAuth));
    }

    private AppUser createUser(String email, AccountRole role) {
        AppUser u = new AppUser(email, "Test User", "not-a-login-password");
        u.setRole(role);
        u.setEmailVerifiedAt(java.time.Instant.now());
        return users.saveAndFlush(u);
    }

    private static Authentication authFor(AppUser u) {
        return new UsernamePasswordAuthenticationToken(u.getUsername(), null, u.getAuthorities());
    }
}
