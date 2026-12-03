package com.cadence.app.workspace;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkspaceService {
    public static final Set<String> SECTIONS = Set.of("profile","routines","goals","habits","lifemix","journal","settings","modules");
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public WorkspaceService(JdbcTemplate jdbc, ObjectMapper mapper) { this.jdbc=jdbc; this.mapper=mapper; }

    /** Backward-compatible access to the account's default workspace. */
    public JsonNode read(UUID owner, String section) { return read(owner, defaultWorkspaceId(owner), section); }
    @Transactional public JsonNode write(UUID owner, String section, JsonNode data) { return write(owner, defaultWorkspaceId(owner), section, data); }
    public Map<String,Object> exportAll(UUID owner) { return exportAll(owner, defaultWorkspaceId(owner)); }
    @Transactional public void importSections(UUID owner, JsonNode sections) { importSections(owner, defaultWorkspaceId(owner), sections); }

    public UUID defaultWorkspaceId(UUID owner) {
        List<UUID> ids=jdbc.query("select id from workspace where owner_user_id=? and is_default=true", (rs,n)->rs.getObject(1,UUID.class), owner);
        if (!ids.isEmpty()) return ids.get(0);
        return jdbc.queryForObject("insert into workspace(owner_user_id,name,is_default) values (?, 'My workspace', true) returning id", UUID.class, owner);
    }

    public List<Map<String,Object>> list(UUID owner) {
        return jdbc.query("select id,name,is_default,created_at,updated_at from workspace where owner_user_id=? order by is_default desc, created_at asc",
            (rs,n)->Map.of("id",rs.getObject("id",UUID.class).toString(),"name",rs.getString("name"),"default",rs.getBoolean("is_default"),"createdAt",rs.getTimestamp("created_at").toInstant().toString()), owner);
    }

    @Transactional public Map<String,Object> create(UUID owner, String name, int limit) {
        String clean=name==null?"":name.trim();
        if(clean.isBlank()||clean.length()>80) throw new IllegalArgumentException("Workspace name must contain 1–80 characters.");
        // Serialize workspace creation per account to enforce the plan quota under concurrency.
        jdbc.queryForObject("select id from app_user where id=? for update", UUID.class, owner);
        Integer count=jdbc.queryForObject("select count(*) from workspace where owner_user_id=?",Integer.class,owner);
        if(count!=null&&count>=limit) throw new WorkspaceLimitException("Your plan allows up to "+limit+" workspace(s). Upgrade to create another workspace.");
        UUID id=jdbc.queryForObject("insert into workspace(owner_user_id,name,is_default) values (?, ?, false) returning id",UUID.class,owner,clean);
        return Map.of("id",id.toString(),"name",clean,"default",false);
    }

    @Transactional public void rename(UUID owner, UUID workspaceId, String name) {
        String clean=name==null?"":name.trim();
        if(clean.isBlank()||clean.length()>80) throw new IllegalArgumentException("Workspace name must contain 1–80 characters.");
        int changed=jdbc.update("update workspace set name=?,updated_at=now() where id=? and owner_user_id=?",clean,workspaceId,owner);
        if(changed==0) throw new WorkspaceNotFoundException();
    }

    @Transactional public void delete(UUID owner, UUID workspaceId) {
        int changed=jdbc.update("delete from workspace where id=? and owner_user_id=? and is_default=false",workspaceId,owner);
        if(changed==0) throw new WorkspaceNotFoundException();
    }

    public JsonNode read(UUID owner, UUID workspaceId, String section) {
        checkSection(section); requireOwned(owner,workspaceId);
        return jdbc.query("select data::text from workspace_section_document where workspace_id=? and section=?",
            rs->rs.next()?parse(rs.getString(1)):mapper.createObjectNode(),workspaceId,section);
    }

    @Transactional public JsonNode write(UUID owner, UUID workspaceId, String section, JsonNode data) {
        checkSection(section); requireOwned(owner,workspaceId); validateSectionShape(section,data);
        try {
            String json=mapper.writeValueAsString(data);
            if(json.getBytes(StandardCharsets.UTF_8).length>1_000_000) throw new IllegalArgumentException("A workspace section cannot exceed 1 MB.");
            jdbc.update("insert into workspace_section_document(workspace_id,section,data,updated_at) values (?, ?, ?::jsonb, now()) on conflict(workspace_id,section) do update set data=excluded.data, updated_at=now()",workspaceId,section,json);
            jdbc.update("update workspace set updated_at=now() where id=? and owner_user_id=?",workspaceId,owner);
            return data;
        } catch(IllegalArgumentException e) { throw e; }
          catch(Exception e) { throw new IllegalStateException("Could not save workspace data",e); }
    }

    public Map<String,Object> exportAll(UUID owner, UUID workspaceId) {
        requireOwned(owner,workspaceId);
        Map<String,Object> data=new LinkedHashMap<>(); for(String section:SECTIONS)data.put(section,read(owner,workspaceId,section));
        String name=jdbc.queryForObject("select name from workspace where id=? and owner_user_id=?",String.class,workspaceId,owner);
        return Map.of("schemaVersion",1,"exportedAt",Instant.now().toString(),"workspaceId",workspaceId.toString(),"workspaceName",name,"sections",data);
    }

    @Transactional public void importSections(UUID owner, UUID workspaceId, JsonNode sections) {
        requireOwned(owner,workspaceId);
        if(sections==null||!sections.isObject()) throw new IllegalArgumentException("Export sections are missing.");
        Iterator<String> names=sections.propertyNames().iterator();
        boolean foundSupportedSection=false;
        while(names.hasNext()) { String section=names.next(); JsonNode data=sections.get(section); if(!SECTIONS.contains(section))continue; validateSectionShape(section,data); write(owner,workspaceId,section,data); foundSupportedSection=true; }
        if(!foundSupportedSection) throw new IllegalArgumentException("No supported workspace sections were found.");
    }

    private void requireOwned(UUID owner, UUID workspaceId) {
        Integer n=jdbc.queryForObject("select count(*) from workspace where id=? and owner_user_id=?",Integer.class,workspaceId,owner);
        if(n==null||n==0) throw new WorkspaceNotFoundException();
    }
    private void validateSectionShape(String section, JsonNode data) {
        if(data==null||!data.isContainer()) throw new IllegalArgumentException("Workspace data must be a JSON object or array.");
        boolean arraySection=Set.of("routines","goals","habits","journal").contains(section);
        if(arraySection&&!data.isArray()) throw new IllegalArgumentException(section+" must be a JSON array.");
        if(Set.of("profile","settings","modules","lifemix").contains(section)&&!data.isObject()) throw new IllegalArgumentException(section+" must be a JSON object.");
        if(arraySection) { int max=section.equals("journal")?5000:1000; if(data.size()>max) throw new IllegalArgumentException(section+" cannot contain more than "+max+" records."); }
        if(section.equals("lifemix")) for(String key:List.of("targets","logs")) { JsonNode entries=data.get(key); if(entries!=null&&!entries.isArray()) throw new IllegalArgumentException("Life Mix "+key+" must be a JSON array."); if(entries!=null&&entries.size()>(key.equals("logs")?10000:1000)) throw new IllegalArgumentException("Life Mix "+key+" contains too many records."); }
    }
    private JsonNode parse(String s) { try{return mapper.readTree(s);}catch(Exception e){throw new IllegalStateException("Stored workspace data is invalid",e);} }
    private void checkSection(String section) { if(!SECTIONS.contains(section)) throw new IllegalArgumentException("Unknown workspace section."); }

    public static class WorkspaceLimitException extends RuntimeException { public WorkspaceLimitException(String m){super(m);} }
    public static class WorkspaceNotFoundException extends RuntimeException { public WorkspaceNotFoundException(){super("Workspace not found.");} }
}
