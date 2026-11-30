package com.taskforge.exception;

import com.taskforge.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ResourceNotFoundException.class)
	ResponseEntity<ApiError> notFound(ResourceNotFoundException ex, HttpServletRequest request) {
		return response(HttpStatus.NOT_FOUND, ex.getMessage(), request, Map.of());
	}

	@ExceptionHandler(IllegalStateException.class)
	ResponseEntity<ApiError> conflict(IllegalStateException ex, HttpServletRequest request) {
		return response(HttpStatus.CONFLICT, ex.getMessage(), request, Map.of());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiError> validation(MethodArgumentNotValidException ex, HttpServletRequest request) {
		Map<String, String> fields = ex.getBindingResult().getFieldErrors().stream()
				.collect(Collectors.toMap(error -> error.getField(), error -> error.getDefaultMessage(),
						(first, ignored) -> first));
		return response(HttpStatus.BAD_REQUEST, "Request validation failed", request, fields);
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	ResponseEntity<ApiError> integrity(DataIntegrityViolationException ex, HttpServletRequest request) {
		return response(HttpStatus.CONFLICT, "A record conflicts with existing data", request, Map.of());
	}

	@ExceptionHandler(IllegalArgumentException.class)
	ResponseEntity<ApiError> badRequest(IllegalArgumentException ex, HttpServletRequest request) {
		return response(HttpStatus.BAD_REQUEST, ex.getMessage(), request, Map.of());
	}

	@ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
	ResponseEntity<ApiError> malformedRequest(Exception ex, HttpServletRequest request) {
		return response(HttpStatus.BAD_REQUEST, "Request contains an invalid value or malformed JSON",
				request, Map.of());
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiError> internalError(Exception ex, HttpServletRequest request) {
		log.error("Unhandled request error for {}", request.getRequestURI(), ex);
		return response(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected server error occurred", request, Map.of());
	}

	private ResponseEntity<ApiError> response(HttpStatus status, String message, HttpServletRequest request,
			Map<String, String> fields) {
		return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(),
				status.getReasonPhrase(), message, request.getRequestURI(), fields));
	}
}
