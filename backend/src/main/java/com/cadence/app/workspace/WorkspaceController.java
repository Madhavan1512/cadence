package com.cadence.app.workspace;

import com.cadence.app.users.*;
import com.cadence.app.subscriptions.*;
import com.cadence.app.billing.PlanEntitlements;
import tools.jackson.databind.JsonNode;
import java.util.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

@RestController
@RequestMapping("/api/workspace")
public class WorkspaceController {
    private final WorkspaceService workspace;
    private final UserRepository users;
    private final SubscriptionRepository subscriptions;
    private final JdbcTemplate jdbc;

    public WorkspaceController(WorkspaceService workspace, UserRepository users, SubscriptionRepository subscriptions, JdbcTemplate jdbc) {
        this.workspace = workspace; this.users = users; this.subscriptions = subscriptions; this.jdbc = jdbc;
    }

    @GetMapping("/{section}")
    public Map<String,Object> get(@PathVariable String section, Authentication authentication) {
        AppUser user = user(authentication);
        return Map.of("section", section, "data", workspace.read(user.getId(), section));
    }

    @PutMapping("/{section}") @Transactional
    public Map<String,Object> put(@PathVariable String section, @RequestBody JsonNode body, Authentication authentication) {
        AppUser user = user(authentication); lockAccount(user);
        JsonNode data = body.has("data") ? body.get("data") : body;
        enforcePlanQuota(user, section, data);
        return Map.of("section", section, "data", workspace.write(user.getId(), section, data));
    }

    @GetMapping("/export")
    public ResponseEntity<?> export(Authentication authentication) {
        AppUser user = user(authentication);
        SubscriptionRecord sub = currentSubscription(user);
        Map<String,Object> full = new LinkedHashMap<>(workspace.exportAll(user.getId()));
        full.put("account", Map.of("displayName", user.getDisplayName(), "email", user.getEmail(), "createdAt", user.getCreatedAt().toString()));
        full.put("subscription", Map.of("plan", sub.getPlan().name(), "status", sub.getStatus().name()));
        var tickets = jdbc.queryForList("select id,subject,status,created_at,updated_at from support_ticket where requester_user_id=? order by created_at", user.getId());
        for (var ticket : tickets) ticket.put("messages", jdbc.queryForList("select body,created_at from support_ticket_message where ticket_id=? order by created_at", ticket.get("id")));
        full.put("supportTickets", tickets);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"cadence-data-export.json\"")
            .contentType(MediaType.APPLICATION_JSON)
            .body(full);
    }

    @PostMapping("/import")
    @Transactional
    public Map<String,Object> importData(@RequestBody JsonNode payload, Authentication authentication) {
        if (payload == null || !payload.path("schemaVersion").canConvertToInt() || payload.path("schemaVersion").asInt() != 1 || !payload.path("sections").isObject()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This is not a supported Cadence export file.");
        }
        AppUser user = user(authentication); lockAccount(user);
        JsonNode sections = payload.path("sections");
        var names = sections.propertyNames().iterator();
        while (names.hasNext()) {
            String section = names.next();
            JsonNode sectionData = sections.get(section);
            if (sectionData == null || !sectionData.isContainer())
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid workspace section in export file.");
            if (Set.of("profile","routines","goals","habits","lifemix","journal","settings","modules").contains(section))
                enforcePlanQuota(user, section, sectionData);
        }
        workspace.importSections(user.getId(), sections);
        return Map.of("message", "Workspace data imported. Account and subscription settings were not changed.");
    }

    private void enforcePlanQuota(AppUser user, String section, JsonNode data) {
        SubscriptionRecord sub = currentSubscription(user);
        Map<String,Object> entitlements = PlanEntitlements.forPlan(sub.getPlan(), sub.getStatus());
        if(section.equals("modules") && WorkspaceImportEntitlementGuard.hasDisallowedChanges(
                Boolean.TRUE.equals(entitlements.get("fullModules")), workspace.read(user.getId(),section), data))
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"Specialist modules are a paid feature. Existing module data remains preserved and exportable.");
        if(section.equals("routines")) {
            JsonNode old = workspace.read(user.getId(), section);
            Set<String> allowedModes = new HashSet<>(); Object modes=entitlements.get("routineLabModes");
            if(modes instanceof Collection<?> values) for(Object value:values) allowedModes.add(String.valueOf(value));
            if(RoutineLabEntitlementGuard.hasDisallowedChanges(old,data,Boolean.TRUE.equals(entitlements.get("routineLab")),allowedModes))
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"This Routine Lab mode is not included in your plan. Existing schedules remain available.");
        }
        int limit = switch (section) {
            case "routines" -> (Integer)entitlements.get("maxRoutines");
            case "goals" -> (Integer)entitlements.get("maxGoals");
            case "habits" -> (Integer)entitlements.get("maxHabits");
            case "lifemix" -> (Integer)entitlements.get("maxLifeMixCategories");
            default -> Integer.MAX_VALUE;
        };
        if(limit==Integer.MAX_VALUE)return;
        JsonNode existing=workspace.read(user.getId(),section);
        int existingCount=section.equals("lifemix")?countLifeMixTargets(existing):(existing.isArray()?existing.size():0);
        int requestedCount=section.equals("lifemix")?countLifeMixTargets(data):(data.isArray()?data.size():0);
        if(requestedCount>limit&&requestedCount>existingCount)
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"Your plan cap has been reached. Existing data remains editable, deletable and exportable; upgrade for more "+section+".");
    }
    private void lockAccount(AppUser user){jdbc.queryForObject("select id from app_user where id=? for update",UUID.class,user.getId());}

    private int countLifeMixTargets(JsonNode value) {
        return value != null && value.isObject() && value.path("targets").isArray() ? value.path("targets").size() : 0;
    }
    private AppUser user(Authentication authentication) {
        AppUser user = users.findByEmailNormalized(authentication.getName()).orElseThrow();
        if (user.getRole() != AccountRole.CUSTOMER) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Customer workspaces are not available to Support or Administrator accounts.");
        return user;
    }
    private SubscriptionRecord currentSubscription(AppUser user) {
        return subscriptions.findFirstByUserIdOrderByCreatedAtDesc(user.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found."));
    }
}
