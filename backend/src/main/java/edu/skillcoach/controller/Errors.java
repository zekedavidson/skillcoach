package edu.skillcoach.controller;

import java.util.Map;
import edu.skillcoach.service.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestControllerAdvice
public class Errors {
    private ResponseEntity<Map<String,Object>> error(int status, String message) {
        return ResponseEntity.status(status).body(Map.of("status",status,"message",message));
    }
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String,Object>> api(ApiException e) { return error(e.status(),e.getMessage()); }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String,Object>> validation(MethodArgumentNotValidException e) {
        var field = e.getBindingResult().getFieldErrors().getFirst();
        return error(400,field.getField()+": "+field.getDefaultMessage());
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, HandlerMethodValidationException.class,
        MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class,
        MissingServletRequestPartException.class})
    public ResponseEntity<Map<String,Object>> invalid(Exception e) { return error(400,"Invalid or missing request fields."); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String,Object>> conflict(Exception e) { return error(409,"This change conflicts with an existing record or relationship."); }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String,Object>> size(Exception e) { return error(413,"Audio must be at most 10 MB."); }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String,Object>> unexpected(Exception e) {
        org.slf4j.LoggerFactory.getLogger(Errors.class).error("Request failed ({})", e.getClass().getSimpleName());
        return error(500,"The request could not be completed. Please try again.");
    }
}
