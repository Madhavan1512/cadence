package com.cadence.app.common;
import java.time.Instant;import java.util.Map;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/health") public class HealthController {
 @GetMapping public Map<String,Object> health(){return Map.of("status","ok","service","cadence-api","timestamp",Instant.now());}
}
