package com.cadence.app.common;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.cadence.app.workspace.WorkspaceService;
import com.cadence.app.devices.DeviceSessionService;
@RestControllerAdvice
public class ApiExceptionHandler {
 @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<?> badRequest(IllegalArgumentException e){return ResponseEntity.badRequest().body(Map.of("error",safe(e.getMessage())));}
 @ExceptionHandler(WorkspaceService.WorkspaceNotFoundException.class) ResponseEntity<?> workspaceNotFound(WorkspaceService.WorkspaceNotFoundException e){return ResponseEntity.status(404).body(Map.of("error",safe(e.getMessage())));}
 @ExceptionHandler(WorkspaceService.WorkspaceLimitException.class) ResponseEntity<?> workspaceLimit(WorkspaceService.WorkspaceLimitException e){return ResponseEntity.status(402).body(Map.of("error",safe(e.getMessage())));}
 @ExceptionHandler(DeviceSessionService.DeviceNotFoundException.class) ResponseEntity<?> deviceNotFound(DeviceSessionService.DeviceNotFoundException e){return ResponseEntity.status(404).body(Map.of("error",safe(e.getMessage())));}
 @ExceptionHandler({BadCredentialsException.class,DisabledException.class,LockedException.class}) ResponseEntity<?> unauthorized(Exception e){return ResponseEntity.status(401).body(Map.of("error","Email, password or account status is not valid."));}
 @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<?> validation(MethodArgumentNotValidException e){return ResponseEntity.badRequest().body(Map.of("error","Please check the submitted fields."));}
 @ExceptionHandler(ResponseStatusException.class) ResponseEntity<?> status(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",safe(e.getReason())));}
 @ExceptionHandler(Exception.class) ResponseEntity<?> other(Exception e){return ResponseEntity.status(500).body(Map.of("error","The request could not be completed. Please try again."));}
 private String safe(String s){return s==null?"Invalid request":s;}
}
