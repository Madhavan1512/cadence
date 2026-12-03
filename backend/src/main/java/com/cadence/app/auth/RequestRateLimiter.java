package com.cadence.app.auth;

import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.HexFormat;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** PostgreSQL-backed atomic rate limiter shared by all application instances. */
@Component
public class RequestRateLimiter {
    private final JdbcTemplate jdbc;
    private final byte[] hashSecret;
    public RequestRateLimiter(JdbcTemplate jdbc,
        @org.springframework.beans.factory.annotation.Value("${app.security.rate-limit-hash-secret:}") String hashSecret) {
        this.jdbc = jdbc;
        if (hashSecret == null || hashSecret.length() < 32) throw new IllegalStateException("RATE_LIMIT_HASH_SECRET must contain at least 32 characters.");
        this.hashSecret = hashSecret.getBytes(StandardCharsets.UTF_8);
    }

    public boolean allow(String scope, String value, int maximum, Duration window) {
        if (maximum < 1 || window.isZero() || window.isNegative()) throw new IllegalArgumentException("Invalid rate-limit policy.");
        String bucket = hash(scope + ":" + (value == null ? "unknown" : value.trim().toLowerCase(java.util.Locale.ROOT)));
        Integer count = jdbc.queryForObject(
            "insert into request_throttle(bucket_key,window_started_at,request_count,updated_at) values (?,now(),1,now()) " +
            "on conflict(bucket_key) do update set " +
            "window_started_at=case when request_throttle.window_started_at <= now() - (? * interval '1 second') then now() else request_throttle.window_started_at end, " +
            "request_count=case when request_throttle.window_started_at <= now() - (? * interval '1 second') then 1 else request_throttle.request_count + 1 end, " +
            "updated_at=now() returning request_count", Integer.class, bucket, window.toSeconds(), window.toSeconds());
        return count != null && count <= maximum;
    }

    @Scheduled(fixedDelay = 3600000L)
    public void cleanExpiredBuckets() {
        jdbc.update("delete from request_throttle where updated_at < now() - interval '48 hours'");
    }

    private String hash(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hashSecret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException("Could not derive rate-limit bucket.", e); }
    }
}
