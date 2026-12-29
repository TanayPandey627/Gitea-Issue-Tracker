package com.gitea.issuetracker;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
@RestControllerAdvice
public class ApiErrorHandler {
    @ExceptionHandler(ApiException.class) public ResponseEntity<Map<String,String>> api(ApiException e){return ResponseEntity.status(e.getStatus()).body(Map.of("error",e.getMessage()));}
    @ExceptionHandler(Exception.class) public ResponseEntity<Map<String,String>> other(Exception e){return ResponseEntity.internalServerError().body(Map.of("error","Internal server error."));}
    @ExceptionHandler(HttpMessageNotReadableException.class) public ResponseEntity<Map<String,String>> malformed(Exception e){return ResponseEntity.badRequest().body(Map.of("error","Request body must be valid JSON."));}
    @ExceptionHandler(org.springframework.web.servlet.NoHandlerFoundException.class) public ResponseEntity<Map<String,String>> missing(Exception e){return ResponseEntity.status(404).body(Map.of("error","Route not found."));}
}
