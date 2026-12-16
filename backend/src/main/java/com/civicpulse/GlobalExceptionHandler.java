package com.civicpulse;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import jakarta.validation.ConstraintViolationException;
import static com.civicpulse.Contracts.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> api(ApiException e) { return ResponseEntity.status(e.status).body(new ApiError(e.code,e.getMessage())); }
    @ExceptionHandler({OptimisticLockingFailureException.class,DuplicateKeyException.class})
    ResponseEntity<ApiError> conflict(Exception e) {
        return ResponseEntity.status(409).body(new ApiError("CONFLICT", "The record changed or already exists. Refresh and try again."));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException e) {
        String message=e.getBindingResult().getFieldErrors().stream().map(x->x.getField()+": "+x.getDefaultMessage()).sorted().findFirst().orElse("Invalid input");
        return ResponseEntity.badRequest().body(new ApiError("VALIDATION",message));
    }
    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class,ConstraintViolationException.class})
    ResponseEntity<ApiError> malformed(Exception e) { return ResponseEntity.badRequest().body(new ApiError("BAD_REQUEST","Invalid request values.")); }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> upload(Exception e) { return ResponseEntity.status(413).body(new ApiError("TOO_LARGE","Photos must be smaller than 5 MB.")); }
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> other(Exception e) {
        // Java 21 type-pattern switch keeps HTTP errors predictable without exposing internals.
        return switch(e) {
            case org.springframework.web.bind.MissingServletRequestParameterException ignored -> error(400,"BAD_REQUEST","A required parameter is missing.");
            case org.springframework.web.multipart.support.MissingServletRequestPartException ignored -> error(400,"BAD_REQUEST","The file part is required.");
            case org.springframework.web.multipart.MultipartException ignored -> error(400,"BAD_REQUEST","Invalid multipart request.");
            case org.springframework.web.servlet.resource.NoResourceFoundException ignored -> error(404,"NOT_FOUND","Resource not found.");
            case org.springframework.web.HttpRequestMethodNotSupportedException ignored -> error(405,"METHOD_NOT_ALLOWED","HTTP method is not supported.");
            case org.springframework.web.HttpMediaTypeNotSupportedException ignored -> error(415,"UNSUPPORTED_MEDIA_TYPE","Unsupported content type.");
            case javax.imageio.IIOException ignored -> error(400,"INVALID_PHOTO","The photo could not be decoded.");
            case org.springframework.dao.DataAccessException ignored -> {
                org.slf4j.LoggerFactory.getLogger(getClass()).error("Database operation failed",e);
                yield error(503,"DATABASE_UNAVAILABLE","Database operation failed. Please retry.");
            }
            default -> {
                org.slf4j.LoggerFactory.getLogger(getClass()).error("Request failed",e);
                yield error(500,"INTERNAL_ERROR","The request could not be completed.");
            }
        };
    }
    private ResponseEntity<ApiError> error(int status,String code,String message) {return ResponseEntity.status(status).body(new ApiError(code,message));}
}

