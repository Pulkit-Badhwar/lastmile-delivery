package com.quickdrop.delivery.common;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import java.util.*;

@RestControllerAdvice
public class Errors extends ResponseEntityExceptionHandler {
    public static class Conflict extends RuntimeException { public Conflict(String m) { super(m); } }
    public static class NotFound extends RuntimeException { public NotFound(String m) { super(m); } }
    public static class BadRequest extends RuntimeException { public BadRequest(String m) { super(m); } }

    @ExceptionHandler(Conflict.class)
    ProblemDetail conflict(Conflict e) { return problem(HttpStatus.CONFLICT, e.getMessage()); }

    @ExceptionHandler(NotFound.class)
    ProblemDetail notFound(NotFound e) { return problem(HttpStatus.NOT_FOUND, e.getMessage()); }

    @ExceptionHandler(BadRequest.class)
    ProblemDetail badRequest(BadRequest e) { return problem(HttpStatus.BAD_REQUEST, e.getMessage()); }

    @ExceptionHandler({OptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    ProblemDetail concurrent(Exception e) { return problem(HttpStatus.CONFLICT, "Concurrent update, please retry"); }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "Validation failed");
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(f -> errors.put(f.getField(), f.getDefaultMessage()));
        body.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(body);
    }

    private ProblemDetail problem(HttpStatus s, String detail) { return ProblemDetail.forStatusAndDetail(s, detail); }
}
