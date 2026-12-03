package com.cadence.app.support;
import com.cadence.app.users.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/support") @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
public class SupportController {
 private final JdbcTemplate jdbc;private final UserRepository users;
 public SupportController(JdbcTemplate jdbc,UserRepository users){this.jdbc=jdbc;this.users=users;}
 @GetMapping("/tickets") public List<Map<String,Object>> assigned(Authentication a){AppUser me=users.findByEmailNormalized(a.getName()).orElseThrow();return jdbc.queryForList("select id,subject,status,created_at,updated_at from support_ticket where assigned_support_user_id=? order by updated_at desc limit 100",me.getId());}
 @GetMapping("/tickets/unassigned") public List<Map<String,Object>> unassigned(){return jdbc.queryForList("select id,subject,status,created_at,updated_at from support_ticket where assigned_support_user_id is null and status in ('OPEN','IN_PROGRESS','WAITING') order by created_at asc limit 100");}
 @PostMapping("/tickets/{id}/claim") @Transactional public Map<String,String> claim(@PathVariable UUID id,Authentication a){
  AppUser me=users.findByEmailNormalized(a.getName()).orElseThrow();
  int claimed=jdbc.update("update support_ticket set assigned_support_user_id=?,status=case when status='OPEN' then 'IN_PROGRESS' else status end,updated_at=now() where id=? and assigned_support_user_id is null",me.getId(),id);
  if(claimed==0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Ticket is already assigned or does not exist.");
  jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,'SUPPORT_TICKET_CLAIMED','SUPPORT_TICKET',?,'{}'::jsonb)",me.getId(),id.toString());
  return Map.of("message","Ticket claimed.");
 }
 @PatchMapping("/tickets/{id}") public Map<String,String> update(@PathVariable UUID id,@RequestBody Map<String,String> body,Authentication a){AppUser me=users.findByEmailNormalized(a.getName()).orElseThrow();String status=body.get("status");if(status==null || !Set.of("OPEN","IN_PROGRESS","WAITING","RESOLVED","CLOSED").contains(status))throw new IllegalArgumentException("Invalid ticket status.");int updated=jdbc.update("update support_ticket set status=?,updated_at=now() where id=? and (assigned_support_user_id=? or ?='ADMIN')",status,id,me.getId(),me.getRole().name());if(updated==0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND,"Ticket not found or not assigned to this account.");return Map.of("message","Ticket updated.");}
}
