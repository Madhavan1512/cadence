package com.cadence.app.workspace;

import com.cadence.app.billing.PlanEntitlements;
import com.cadence.app.subscriptions.*;
import com.cadence.app.users.*;
import tools.jackson.databind.JsonNode;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/workspaces")
public class WorkspaceManagementController {
    private final WorkspaceService workspaces; private final UserRepository users; private final SubscriptionRepository subscriptions; private final JdbcTemplate jdbc;
    public WorkspaceManagementController(WorkspaceService workspaces,UserRepository users,SubscriptionRepository subscriptions,JdbcTemplate jdbc){this.workspaces=workspaces;this.users=users;this.subscriptions=subscriptions;this.jdbc=jdbc;}

    @GetMapping public Map<String,Object> list(Authentication a){AppUser u=user(a);SubscriptionRecord sub=subscription(u);return Map.of("items",workspaces.list(u.getId()),"entitlements",PlanEntitlements.forPlan(sub.getPlan(),sub.getStatus()));}

    /** Plus/Pro-only plan-sized aggregate for one workspace; returns summary counts, never raw task or journal records. */
    @GetMapping("/advanced-insights") public Map<String,Object> advancedInsights(@RequestParam UUID workspaceId,@RequestParam(required=false) String endDate,Authentication a){
        AppUser u=user(a);SubscriptionRecord sub=subscription(u);Map<String,Object> entitlements=PlanEntitlements.forPlan(sub.getPlan(),sub.getStatus());
        if(!Boolean.TRUE.equals(entitlements.get("advancedInsights")))throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"Advanced progress history is included with Plus and Pro.");
        int historyDays=(Integer)entitlements.get("insightHistoryDays");
        if(historyDays<1||historyDays>90)throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,"The plan's insight-history allowance is not configured correctly.");
        LocalDate end;try{end=(endDate==null||endDate.isBlank())?LocalDate.now():LocalDate.parse(endDate);}catch(DateTimeParseException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a valid date in YYYY-MM-DD format.");}
        JsonNode routines=workspaces.read(u.getId(),workspaceId,"routines"),habits=workspaces.read(u.getId(),workspaceId,"habits");List<Map<String,Object>> days=new ArrayList<>();int totalRoutineDue=0,totalRoutineDone=0,totalHabitDue=0,totalHabitDone=0;
        for(int offset=historyDays-1;offset>=0;offset--){LocalDate date=end.minusDays(offset);int routineDue=0,routineDone=0,habitDue=0,habitDone=0;
            if(routines.isArray())for(JsonNode item:routines)if(routineDue(item,date)){routineDue++;if(routineDone(item,date))routineDone++;}
            if(habits.isArray())for(JsonNode item:habits)if(habitDue(item,date)){habitDue++;if(dateInArray(item,"completedDates",date.toString())||(item.path("done").asBoolean(false)&&date.equals(LocalDate.now())))habitDone++;}
            totalRoutineDue+=routineDue;totalRoutineDone+=routineDone;totalHabitDue+=habitDue;totalHabitDone+=habitDone;
            Map<String,Object> row=new LinkedHashMap<>();row.put("date",date.toString());row.put("routineDue",routineDue);row.put("routineDone",routineDone);row.put("habitDue",habitDue);row.put("habitDone",habitDone);row.put("routinePercent",routineDue==0?0:Math.round(100.0*routineDone/routineDue));row.put("habitPercent",habitDue==0?0:Math.round(100.0*habitDone/habitDue));days.add(row);
        }
        return Map.of("workspaceId",workspaceId.toString(),"endDate",end.toString(),"historyDays",historyDays,"days",days,"routineCompletionPercent",totalRoutineDue==0?0:Math.round(100.0*totalRoutineDone/totalRoutineDue),"habitCompletionPercent",totalHabitDue==0?0:Math.round(100.0*totalHabitDone/totalHabitDue));
    }

    /** Pro-only aggregate across workspaces owned by the signed-in customer. Returns counts, not raw records. */
    @GetMapping("/cross-workspace-insights") public Map<String,Object> crossWorkspaceInsights(@RequestParam(required=false) String date, Authentication a){
        AppUser u=user(a);SubscriptionRecord sub=subscription(u);
        Map<String,Object> entitlements=PlanEntitlements.forPlan(sub.getPlan(),sub.getStatus());
        if(!Boolean.TRUE.equals(entitlements.get("crossWorkspaceInsights")))
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"Cross-workspace insights are a Pro feature. Your workspace data remains available independently.");
        LocalDate selected;try{selected=(date==null||date.isBlank())?LocalDate.now():LocalDate.parse(date);}catch(DateTimeParseException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a valid date in YYYY-MM-DD format.");}
        List<Map<String,Object>> summaries=new ArrayList<>();
        for(Map<String,Object> row:workspaces.list(u.getId())){
            UUID id=UUID.fromString((String)row.get("id"));
            JsonNode routines=workspaces.read(u.getId(),id,"routines"),goals=workspaces.read(u.getId(),id,"goals"),habits=workspaces.read(u.getId(),id,"habits");
            int routineDue=0,routineDone=0,goalCount=0,goalDone=0,habitDue=0,habitDone=0;
            if(routines.isArray())for(JsonNode item:routines){if(routineDue(item,selected)){routineDue++;if(routineDone(item,selected))routineDone++;}}
            if(goals.isArray())for(JsonNode goal:goals){goalCount++;if(goalDone(goal))goalDone++;}
            if(habits.isArray())for(JsonNode habit:habits){if(habitDue(habit,selected)){habitDue++;if(dateInArray(habit,"completedDates",selected.toString())||(habit.path("done").asBoolean(false)&&selected.equals(LocalDate.now())))habitDone++;}}
            Map<String,Object> summary=new LinkedHashMap<>();summary.put("workspaceId",id.toString());summary.put("name",row.get("name"));summary.put("routinesDue",routineDue);summary.put("routinesDone",routineDone);summary.put("goals",goalCount);summary.put("goalsDone",goalDone);summary.put("habitsDue",habitDue);summary.put("habitsDone",habitDone);summaries.add(summary);
        }
        return Map.of("date",selected.toString(),"workspaces",summaries);
    }
    @PostMapping @Transactional public Map<String,Object> create(@RequestBody(required=false) Map<String,String> body,Authentication a){
        AppUser u=user(a);int limit=(Integer)PlanEntitlements.forPlan(subscription(u).getPlan(),subscription(u).getStatus()).get("maxWorkspaces");
        try{return workspaces.create(u.getId(),body==null?null:body.get("name"),limit);}catch(WorkspaceService.WorkspaceLimitException e){throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,e.getMessage());}
    }
    @PatchMapping("/{workspaceId}") @Transactional public Map<String,Object> rename(@PathVariable UUID workspaceId,@RequestBody Map<String,String> body,Authentication a){AppUser u=user(a);workspaces.rename(u.getId(),workspaceId,body==null?null:body.get("name"));return Map.of("message","Workspace renamed.");}
    @DeleteMapping("/{workspaceId}") @Transactional public ResponseEntity<Void> delete(@PathVariable UUID workspaceId,Authentication a){workspaces.delete(user(a).getId(),workspaceId);return ResponseEntity.noContent().build();}

    @GetMapping("/{workspaceId}/{section}") public Map<String,Object> read(@PathVariable UUID workspaceId,@PathVariable String section,Authentication a){AppUser u=user(a);return Map.of("workspaceId",workspaceId.toString(),"section",section,"data",workspaces.read(u.getId(),workspaceId,section));}
    @PutMapping("/{workspaceId}/{section}") @Transactional public Map<String,Object> write(@PathVariable UUID workspaceId,@PathVariable String section,@RequestBody JsonNode body,Authentication a){
        AppUser u=user(a);lockAccount(u);JsonNode data=body!=null&&body.has("data")?body.get("data"):body;enforceQuota(u,workspaceId,section,data);
        return Map.of("workspaceId",workspaceId.toString(),"section",section,"data",workspaces.write(u.getId(),workspaceId,section,data));
    }
    @GetMapping("/export") public ResponseEntity<?> exportAccount(Authentication a){
        AppUser u=user(a);List<Map<String,Object>> items=new ArrayList<>();
        for(Map<String,Object> item:workspaces.list(u.getId())){UUID id=UUID.fromString((String)item.get("id"));items.add(workspaces.exportAll(u.getId(),id));}
        Map<String,Object> result=new LinkedHashMap<>();result.put("format","cadence-account-export");result.put("schemaVersion",1);result.put("exportedAt",java.time.Instant.now().toString());result.put("account",Map.of("displayName",u.getDisplayName(),"email",u.getEmail()));result.put("workspaces",items);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"account-data-export.json\"").contentType(MediaType.APPLICATION_JSON).body(result);
    }

    @GetMapping("/{workspaceId}/export") public ResponseEntity<?> export(@PathVariable UUID workspaceId,Authentication a){
        AppUser u=user(a);Map<String,Object> result=new LinkedHashMap<>(workspaces.exportAll(u.getId(),workspaceId));
        result.put("account",Map.of("displayName",u.getDisplayName(),"email",u.getEmail()));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"workspace-export-"+workspaceId+".json\"").contentType(MediaType.APPLICATION_JSON).body(result);
    }
    @PostMapping("/{workspaceId}/import") @Transactional public Map<String,Object> importData(@PathVariable UUID workspaceId,@RequestBody JsonNode payload,Authentication a){
        if(payload==null||!payload.path("schemaVersion").canConvertToInt()||payload.path("schemaVersion").asInt()!=1||!payload.path("sections").isObject())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"This is not a supported workspace export.");
        AppUser u=user(a);lockAccount(u);JsonNode sections=payload.path("sections");Iterator<String> keys=sections.propertyNames().iterator();while(keys.hasNext()){String section=keys.next();if(WorkspaceService.SECTIONS.contains(section))enforceQuota(u,workspaceId,section,sections.get(section));}
        workspaces.importSections(u.getId(),workspaceId,sections);return Map.of("message","Workspace imported. Account and billing settings were not changed.");
    }

    private void enforceQuota(AppUser user,UUID workspaceId,String section,JsonNode requested){
        SubscriptionRecord sub=subscription(user);Map<String,Object> entitlements=PlanEntitlements.forPlan(sub.getPlan(),sub.getStatus());
        if(section.equals("modules")&&WorkspaceImportEntitlementGuard.hasDisallowedChanges(
                Boolean.TRUE.equals(entitlements.get("fullModules")),workspaces.read(user.getId(),workspaceId,section),requested))
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"Specialist modules are a paid feature. Your existing module data is preserved and remains available in your export; upgrade to edit or add module records.");
        if(section.equals("routines")) {
            JsonNode old=workspaces.read(user.getId(),workspaceId,section);
            Set<String> allowedModes=new HashSet<>();Object modes=entitlements.get("routineLabModes");if(modes instanceof Collection<?> values)for(Object value:values)allowedModes.add(String.valueOf(value));
            if(RoutineLabEntitlementGuard.hasDisallowedChanges(old,requested,Boolean.TRUE.equals(entitlements.get("routineLab")),allowedModes))
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"This Routine Lab mode is not included in your plan. Existing schedules remain available; choose an included mode or upgrade.");
        }
        int limit=switch(section){case "routines"->(Integer)entitlements.get("maxRoutines");case "goals"->(Integer)entitlements.get("maxGoals");case "habits"->(Integer)entitlements.get("maxHabits");case "lifemix"->(Integer)entitlements.get("maxLifeMixCategories");default->Integer.MAX_VALUE;};
        if(limit==Integer.MAX_VALUE)return;
        JsonNode existing=workspaces.read(user.getId(),workspaceId,section);
        int oldCount=section.equals("lifemix")?lifeMixCount(existing):(existing.isArray()?existing.size():0);
        int newCount=section.equals("lifemix")?lifeMixCount(requested):(requested!=null&&requested.isArray()?requested.size():0);
        if(newCount>limit&&newCount>oldCount)throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"Free plan cap reached. Your existing data remains editable and exportable; upgrade for more "+section+".");
    }
    private boolean routineDue(JsonNode item,LocalDate date){
        String start=item.path("startDate").asText(item.path("date").asText(""));String end=item.path("endDate").asText("");LocalDate startDate=safeDate(start),endDate=safeDate(end);
        if(!start.isBlank()&&startDate==null)return false;if(!end.isBlank()&&endDate==null)return false;
        if(startDate!=null&&date.isBefore(startDate))return false;if(endDate!=null&&date.isAfter(endDate))return false;
        if(dateInArray(item,"skippedDates",date.toString()))return false;String recurrence=item.path("recurrence").asText("once");
        return switch(recurrence){case "daily"->true;case "weekdays"->date.getDayOfWeek().getValue()<=5;case "weekly"->{JsonNode days=item.path("daysOfWeek");if(days.isArray()&&!days.isEmpty()){boolean found=false;for(JsonNode day:days)if(day.asInt(-1)==date.getDayOfWeek().getValue()%7)found=true;yield found;}yield startDate!=null&&date.getDayOfWeek()==startDate.getDayOfWeek();}default->startDate!=null&&date.equals(startDate);};
    }
    private boolean routineDone(JsonNode item,LocalDate date){if(item.path("recurrence").asText("once").equals("once"))return item.path("done").asBoolean(false);return dateInArray(item,"completedDates",date.toString());}
    private boolean habitDue(JsonNode item,LocalDate date){String start=item.path("startDate").asText("");String end=item.path("endDate").asText("");LocalDate startDate=safeDate(start),endDate=safeDate(end);if((!start.isBlank()&&startDate==null)||(!end.isBlank()&&endDate==null))return false;if(startDate!=null&&date.isBefore(startDate))return false;if(endDate!=null&&date.isAfter(endDate))return false;String frequency=item.path("frequency").asText("daily");if(frequency.equals("weekdays"))return date.getDayOfWeek().getValue()<=5;if(frequency.equals("weekly")){JsonNode days=item.path("daysOfWeek");if(days.isArray()&&!days.isEmpty()){for(JsonNode day:days)if(day.asInt(-1)==date.getDayOfWeek().getValue()%7)return true;return false;}return startDate!=null&&date.getDayOfWeek()==startDate.getDayOfWeek();}return true;}
    private LocalDate safeDate(String value){if(value==null||value.isBlank())return null;try{return LocalDate.parse(value);}catch(DateTimeParseException ex){return null;}}
    private boolean goalDone(JsonNode goal){JsonNode milestones=goal.path("milestones");if(!milestones.isArray()||milestones.isEmpty())return goal.path("done").asBoolean(false)||goal.path("progress").asInt(0)>=100;for(JsonNode milestone:milestones)if(!milestone.path("done").asBoolean(false))return false;return true;}
    private boolean dateInArray(JsonNode node,String field,String value){JsonNode values=node.path(field);if(!values.isArray())return false;for(JsonNode item:values)if(item.asText().equals(value))return true;return false;}
    private void lockAccount(AppUser user){jdbc.queryForObject("select id from app_user where id=? for update",UUID.class,user.getId());}
    private int lifeMixCount(JsonNode n){return n!=null&&n.isObject()&&n.path("targets").isArray()?n.path("targets").size():0;}
    private AppUser user(Authentication a){if(a==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);AppUser u=users.findByEmailNormalized(a.getName()).orElseThrow();if(u.getRole()!=AccountRole.CUSTOMER)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Customer workspaces are not available to support or administrator accounts.");return u;}
    private SubscriptionRecord subscription(AppUser u){return subscriptions.findFirstByUserIdOrderByCreatedAtDesc(u.getId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Subscription not found."));}
}
