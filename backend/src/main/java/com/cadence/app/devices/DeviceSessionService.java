package com.cadence.app.devices;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceSessionService {
    private static final Duration SESSION_WINDOW=Duration.ofMinutes(30);
    private final JdbcTemplate jdbc;
    public DeviceSessionService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    @Transactional public void register(UUID userId,String deviceToken,String sessionId,String label,int maxDevices){
        if(blank(deviceToken)||blank(sessionId))throw new IllegalArgumentException("Secure device registration is unavailable. Refresh the login page and try again.");
        String deviceHash=hash(deviceToken),sessionHash=hash(sessionId);
        // Serialize registrations per account so parallel logins cannot overrun the
        // configured browser-profile limit. The row lock is held until transaction end.
        jdbc.queryForObject("select id from app_user where id=? for update", UUID.class, userId);
        // A browser token identifies a browser profile, not a physical device. Reusing
        // a previously revoked token is allowed after a fresh successful login so that
        // the account recovery flow does not permanently lock the owner out.
        Integer activeOtherDevices=jdbc.queryForObject(
            "select count(*) from user_device_session where user_id=? and device_token_hash<>? and revoked_at is null and expires_at>now()",
            Integer.class,userId,deviceHash);
        if(activeOtherDevices!=null&&activeOtherDevices>=maxDevices)
            throw new DeviceLimitException("This account already has the maximum number of active browser sessions. Sign out from another browser or use device reset to recover access.");
        jdbc.update("""
            insert into user_device_session(user_id,device_token_hash,session_id_hash,device_label,expires_at,revoked_at,last_seen_at)
            values (?,?,?,?,now()+interval '30 minutes',null,now())
            on conflict (user_id,device_token_hash) do update
              set session_id_hash=excluded.session_id_hash,
                  device_label=excluded.device_label,
                  last_seen_at=now(),
                  expires_at=now()+interval '30 minutes',
                  revoked_at=null
            """,userId,deviceHash,sessionHash,safeLabel(label));
    }

    public boolean authorizeAndTouch(UUID userId,String deviceToken,String sessionId){
        if(blank(deviceToken)||blank(sessionId))return false;
        int updated=jdbc.update("update user_device_session set last_seen_at=now(),expires_at=now()+interval '30 minutes' where user_id=? and device_token_hash=? and session_id_hash=? and revoked_at is null and expires_at>now()",userId,hash(deviceToken),hash(sessionId));
        return updated==1;
    }

    @Transactional public void revokeAll(UUID userId){jdbc.update("update user_device_session set revoked_at=now() where user_id=? and revoked_at is null",userId);}
    @Transactional public void revoke(UUID userId,UUID deviceId){int n=jdbc.update("update user_device_session set revoked_at=now() where id=? and user_id=? and revoked_at is null",deviceId,userId);if(n==0)throw new DeviceNotFoundException();}
    @Transactional public void revokeCurrent(UUID userId,String deviceToken){if(!blank(deviceToken))jdbc.update("update user_device_session set revoked_at=now() where user_id=? and device_token_hash=? and revoked_at is null",userId,hash(deviceToken));}
    public List<Map<String,Object>> list(UUID userId,String currentDeviceToken){
        String current=blank(currentDeviceToken)?"":hash(currentDeviceToken);
        return jdbc.query("select id,device_label,created_at,last_seen_at,expires_at,device_token_hash from user_device_session where user_id=? and revoked_at is null and expires_at>now() order by last_seen_at desc",
            (rs,n)->Map.of("id",rs.getObject("id",UUID.class).toString(),"label",rs.getString("device_label"),"createdAt",rs.getTimestamp("created_at").toInstant().toString(),"lastSeenAt",rs.getTimestamp("last_seen_at").toInstant().toString(),"current",MessageDigest.isEqual(current.getBytes(StandardCharsets.US_ASCII),rs.getString("device_token_hash").getBytes(StandardCharsets.US_ASCII))),userId);
    }
    public static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
    private boolean blank(String value){return value==null||value.isBlank()||value.length()>512;}
    private String safeLabel(String value){if(value==null||value.isBlank())return "Browser device";String clean=value.replaceAll("[\\p{Cntrl}]"," ").trim();return clean.length()>150?clean.substring(0,150):clean;}
    public static class DeviceLimitException extends RuntimeException{public DeviceLimitException(String message){super(message);}}
    public static class DeviceNotFoundException extends RuntimeException{public DeviceNotFoundException(){super("Device session not found.");}}
}
