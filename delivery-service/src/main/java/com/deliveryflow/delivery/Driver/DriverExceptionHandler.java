package com.deliveryflow.delivery.Driver;

import java.time.Instant;
import com.deliveryflow.delivery.Exception.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(basePackageClasses = {DriverController.class, DriverOperatorController.class})
public class DriverExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> statusError(ResponseStatusException ex, HttpServletRequest request) {
        int status = ex.getStatusCode().value();
        String code = status == 404 ? "NOT_FOUND" : status == 409 ? "CONFLICT" : "SERVICE_UNAVAILABLE";
        return ResponseEntity.status(ex.getStatusCode()).body(new ApiError(Instant.now(), status, code,
            ex.getReason(), request.getRequestURI(), null, null));
    }
    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> badRequest(Exception ex, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(new ApiError(Instant.now(), 400, "INVALID_REQUEST",
            "Некорректный параметр запроса", request.getRequestURI(), null, null));
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, TransientDataAccessResourceException.class,
        QueryTimeoutException.class, CannotCreateTransactionException.class})
    public ResponseEntity<ApiError> unavailable(Exception ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ApiError(Instant.now(), 503,
            "SERVICE_UNAVAILABLE", "Данные временно недоступны", request.getRequestURI(), null, null));
    }
}
