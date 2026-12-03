package com.cadence.app.support;

import com.cadence.app.auth.MailDeliveryService;
import com.cadence.app.users.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController @RequestMapping("/api/tickets")
public class TicketController {
    private final JdbcTemplate jdbc; private final UserRepository users;
    private final MailDeliveryService mail;
    private final String publicUrl;
    public TicketController(JdbcTemplate jdbc, UserRepository users, ObjectProvider<MailDeliveryService> mail, @Value("${app.public-url:http://localhost:8080}") String publicUrl) {
        this.jdbc = jdbc; this.users = users; this.mail = mail.getIfAvailable(); this.publicUrl = publicUrl;
    }
    public record TicketRequest(@NotBlank @Size(max=180) String subject) {}
    public record MessageRequest(@NotBlank @Size(max=10000) String body) {}

    @PostMapping public Map<String,Object> create(@Valid @RequestBody TicketRequest request, Authentication auth) {
        AppUser user = current(auth); UUID id = UUID.randomUUID();
        jdbc.update("insert into support_ticket(id,requester_user_id,subject,status) values(?,?,?,'OPEN')", id, user.getId(), request.subject());
        return Map.of("id", id, "status", "OPEN", "message", "Support request created.");
    }
    @GetMapping public List<Map<String,Object>> mine(Authentication auth) {
        AppUser user = current(auth);
        return jdbc.queryForList("select id,subject,status,created_at,updated_at from support_ticket where requester_user_id=? order by updated_at desc limit 100", user.getId());
    }
    @GetMapping("/{id}/messages") public List<Map<String,Object>> messages(@PathVariable UUID id, Authentication auth) {
        AppUser actor = current(auth); ensureParticipant(id, actor);
        return jdbc.queryForList("select m.id,m.body,m.created_at,u.display_name as author, u.role as author_role from support_ticket_message m join app_user u on u.id=m.author_user_id where m.ticket_id=? order by m.created_at asc limit 250", id);
    }
    @PostMapping("/{id}/messages") public Map<String,Object> message(@PathVariable UUID id, @Valid @RequestBody MessageRequest request, Authentication auth) {
        AppUser actor = current(auth); ensureParticipant(id, actor); UUID messageId = UUID.randomUUID();
        jdbc.update("insert into support_ticket_message(id,ticket_id,author_user_id,body) values(?,?,?,?)", messageId, id, actor.getId(), request.body());
        jdbc.update("update support_ticket set updated_at=now(),status=case when status='RESOLVED' then 'OPEN' else status end where id=?", id);
        if (actor.getRole() != AccountRole.CUSTOMER && mail != null) {
            String requesterEmail = jdbc.query("select u.email from support_ticket t join app_user u on u.id=t.requester_user_id where t.id=?",
                rs -> rs.next() ? rs.getString(1) : null, id);
            if (requesterEmail != null && !requesterEmail.isBlank()) {
                try { mail.send(requesterEmail, "Update on your Cadence support request", "A support team member replied to your request. Sign in to view the conversation: " + publicUrl + "/app.html", "SUPPORT_REPLY"); }
                catch (Exception ignored) { }
            }
        }
        return Map.of("id", messageId, "message", "Reply added.");
    }
    private void ensureParticipant(UUID ticketId, AppUser actor) {
        Integer allowed;
        if (actor.getRole() == AccountRole.ADMIN) allowed = jdbc.queryForObject("select count(*) from support_ticket where id=?", Integer.class, ticketId);
        else if (actor.getRole() == AccountRole.SUPPORT) allowed = jdbc.queryForObject("select count(*) from support_ticket where id=? and assigned_support_user_id=?", Integer.class, ticketId, actor.getId());
        else allowed = jdbc.queryForObject("select count(*) from support_ticket where id=? and requester_user_id=?", Integer.class, ticketId, actor.getId());
        if (allowed == null || allowed == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found or not accessible.");
    }
    private AppUser current(Authentication auth) { return users.findByEmailNormalized(auth.getName()).orElseThrow(); }
}
