package com.cadence.app.admin;
import com.cadence.app.billing.RazorpayClient;
import com.cadence.app.billing.SubscriptionSyncService;
import com.cadence.app.subscriptions.SubscriptionRecord;
import com.cadence.app.subscriptions.SubscriptionRepository;
import com.cadence.app.users.*;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/admin") @PreAuthorize("hasRole('ADMIN')")
public class AdminController {
 private final UserRepository users;private final JdbcTemplate jdbc;
 private final RazorpayClient razorpay;private final SubscriptionRepository subscriptions;private final SubscriptionSyncService syncService;
 private final boolean checkoutEnabled;private final String webhookSecret;
 public AdminController(UserRepository users,JdbcTemplate jdbc,RazorpayClient razorpay,SubscriptionRepository subscriptions,SubscriptionSyncService syncService,
  @Value("${app.billing.checkout-enabled:false}") boolean checkoutEnabled,
  @Value("${app.razorpay.webhook-secret:}") String webhookSecret){
  this.users=users;this.jdbc=jdbc;this.razorpay=razorpay;this.subscriptions=subscriptions;this.syncService=syncService;this.checkoutEnabled=checkoutEnabled;this.webhookSecret=webhookSecret;
 }
 @GetMapping("/overview") public Map<String,Object> overview(){
  Integer customers=jdbc.queryForObject("select count(*) from app_user where role='CUSTOMER' and disabled_at is null",Integer.class);
  Integer active=jdbc.queryForObject("select count(*) from subscription where status in ('TRIALING','ACTIVE')",Integer.class);
  Integer tickets=jdbc.queryForObject("select count(*) from support_ticket where status in ('OPEN','IN_PROGRESS','WAITING')",Integer.class);
  Long revenue=jdbc.queryForObject("select coalesce(sum(amount_minor),0)::bigint from payment_event where provider='RAZORPAY' and event_type='subscription.charged' and verified_at is not null and currency='INR'",Long.class);
  Integer refunds=jdbc.queryForObject("select count(*) from payment_event where provider='RAZORPAY' and event_type like 'refund.%' and verified_at is not null",Integer.class);
  Integer disputes=jdbc.queryForObject("select count(*) from payment_event where provider='RAZORPAY' and event_type like 'payment.dispute.%' and verified_at is not null",Integer.class);
  Map<String,Object> result=new LinkedHashMap<>();
  result.put("customers",customers==null?0:customers);
  result.put("activeSubscriptions",active==null?0:active);
  result.put("openTickets",tickets==null?0:tickets);
  result.put("verifiedRevenueInrMinor",revenue==null?0:revenue);
  result.put("refundEvents",refunds==null?0:refunds);
  result.put("disputeEvents",disputes==null?0:disputes);
  result.put("revenueCurrency","INR");
  result.put("revenueNote","Gross captured charge events only; excludes refunds, taxes and gateway settlement fees.");
  return result;
 }
 @PutMapping("/tickets/{id}/assign") @Transactional public Map<String,String> assignTicket(@PathVariable UUID id,@RequestBody Map<String,String> body,Authentication actor){
  String rawSupportId=body==null?null:body.get("supportUserId");
  if(rawSupportId==null||rawSupportId.isBlank()){
   int cleared=jdbc.update("update support_ticket set assigned_support_user_id=null,updated_at=now() where id=?",id);
   if(cleared==0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND,"Ticket not found.");
   jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values ((select id from app_user where email_normalized=?),'SUPPORT_TICKET_UNASSIGNED','SUPPORT_TICKET',?,'{}'::jsonb)",actor.getName(),id.toString());
   return Map.of("message","Ticket unassigned.");
  }
  UUID supportId;try{supportId=UUID.fromString(rawSupportId.trim());}catch(Exception e){throw new IllegalArgumentException("Select a valid support account.");}
  int changed=jdbc.update("update support_ticket set assigned_support_user_id=?,updated_at=now() where id=? and exists(select 1 from app_user where id=? and role='SUPPORT' and disabled_at is null)",supportId,id,supportId);
  if(changed==0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND,"Ticket or active support account not found.");
  jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values ((select id from app_user where email_normalized=?),'SUPPORT_TICKET_ASSIGNED','SUPPORT_TICKET',?,jsonb_build_object('supportUserId',?))",actor.getName(),id.toString(),supportId.toString());
  return Map.of("message","Ticket assigned.");
 }
 @GetMapping("/subscriptions") public List<Map<String,Object>> subscriptions(){return jdbc.queryForList("select s.id,s.user_id,u.email,s.plan,s.status,s.trial_ends_at,s.export_grace_ends_at,s.current_period_ends_at,s.cancel_at_period_end,s.created_at from subscription s join app_user u on u.id=s.user_id order by s.created_at desc limit 500");}
 @GetMapping("/tickets") public List<Map<String,Object>> tickets(){return jdbc.queryForList("select t.id,t.subject,t.status,t.created_at,t.updated_at,u.email as requester_email,s.email as assigned_support_email from support_ticket t join app_user u on u.id=t.requester_user_id left join app_user s on s.id=t.assigned_support_user_id order by t.updated_at desc limit 500");}
 @GetMapping("/billing/readiness") public Map<String,Object> billingReadiness(){
  Map<String,Object> out=new LinkedHashMap<>();
  out.put("checkoutEnabled",checkoutEnabled);
  out.put("credentialsConfigured",razorpay.hasCredentials());
  out.put("webhookSecretConfigured",webhookSecret!=null&&!webhookSecret.isBlank());
  out.put("plans",razorpay.planReadiness());
  return out;
 }
 @PostMapping("/billing/reconcile/{subscriptionId}") @Transactional public Map<String,Object> reconcileSubscription(@PathVariable UUID subscriptionId,Authentication actor){
  SubscriptionRecord sub=subscriptions.findById(subscriptionId).orElseThrow(()->new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND,"Subscription not found."));
  AppUser admin=users.findByEmailNormalized(actor.getName()).orElseThrow();
  String providerStatus=syncService.reconcile(sub,admin.getId());
  return Map.of("subscriptionId",sub.getId(),"providerStatus",providerStatus,"localStatus",sub.getStatus().name());
 }
 @GetMapping("/audit-events") public List<Map<String,Object>> auditEvents(){
  return jdbc.queryForList("select e.id,e.action,e.target_type,e.target_id,e.metadata_redacted::text as metadata,e.created_at,u.email as actor_email from audit_event e left join app_user u on u.id=e.actor_user_id order by e.created_at desc limit 200");
 }
 @GetMapping("/payments") public List<Map<String,Object>> payments(){return jdbc.queryForList("select provider_event_id,event_type,amount_minor,currency,verified_at,processed_at,received_at from payment_event where verified_at is not null order by received_at desc limit 500");}
 @GetMapping("/support-users") public List<Map<String,Object>> supportUsers(){return jdbc.queryForList("select id,email,display_name from app_user where role='SUPPORT' and disabled_at is null order by display_name");}
 @GetMapping("/users") public List<Map<String,Object>> users(@RequestParam(defaultValue="0") int page){return users.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0,Math.min(page,1000)),50)).getContent().stream().map(u->Map.<String,Object>of("id",u.getId(),"email",u.getEmail(),"displayName",u.getDisplayName(),"role",u.getRole().name(),"verified",u.isEnabled(),"disabled",u.getDisabledAt()!=null,"createdAt",u.getCreatedAt())).toList();}
 @PutMapping("/users/{id}/status") @Transactional public Map<String,Object> setUserStatus(@PathVariable UUID id,@RequestBody Map<String,Boolean> body,Authentication actor){
  boolean disabled=Boolean.TRUE.equals(body==null?null:body.get("disabled"));
  AppUser user=users.findById(id).orElseThrow();
  if(disabled && user.getEmailNormalized().equals(actor.getName())) throw new IllegalArgumentException("Administrators cannot disable their own account.");
  if(disabled && user.getRole()==AccountRole.ADMIN){Integer admins=jdbc.queryForObject("select count(*) from app_user where role='ADMIN' and disabled_at is null",Integer.class);if(admins!=null&&admins<=1)throw new IllegalArgumentException("The last active administrator cannot be disabled.");}
  user.setDisabledAt(disabled?Instant.now():null);
  if(disabled){
   jdbc.update("delete from SPRING_SESSION where PRINCIPAL_NAME=?",user.getEmailNormalized());
   jdbc.update("update user_device_session set revoked_at=now() where user_id=? and revoked_at is null",user.getId());
   if(user.getRole()==AccountRole.SUPPORT)jdbc.update("update support_ticket set assigned_support_user_id=null where assigned_support_user_id=?",user.getId());
  }
  jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values ((select id from app_user where email_normalized=?),?,'APP_USER',?,jsonb_build_object('disabled',?))",actor.getName(),disabled?"USER_DISABLED":"USER_ENABLED",id.toString(),disabled);
  return Map.of("disabled",disabled,"message",disabled?"Account disabled and active sessions revoked.":"Account re-enabled.");
 }
 @PutMapping("/users/{id}/role") @Transactional public Map<String,String> changeRole(@PathVariable UUID id,@RequestBody Map<String,String> body,Authentication actor){
  AccountRole role;try{role=AccountRole.valueOf(body.getOrDefault("role", ""));}catch(Exception e){throw new IllegalArgumentException("Unsupported role.");}
  AppUser user=users.findById(id).orElseThrow();if(user.getEmailNormalized().equals(actor.getName()))throw new IllegalArgumentException("Administrators cannot change their own role.");
  if(user.getRole()==AccountRole.ADMIN && role!=AccountRole.ADMIN){Integer admins=jdbc.queryForObject("select count(*) from app_user where role='ADMIN' and disabled_at is null",Integer.class);if(admins!=null&&admins<=1)throw new IllegalArgumentException("The last active administrator cannot be demoted.");}
  user.setRole(role);
  if(user.getRole()!=AccountRole.SUPPORT)jdbc.update("update support_ticket set assigned_support_user_id=null where assigned_support_user_id=?",user.getId());jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values ((select id from app_user where email_normalized=?),'USER_ROLE_CHANGED','APP_USER',?,jsonb_build_object('newRole',?))",actor.getName(),id.toString(),role.name());return Map.of("message","Role updated.");
 }
}
