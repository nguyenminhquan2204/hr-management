package com.hrmanagement.exception;

import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {

        private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

        private final Messages messages;

        public GlobalExceptionHandler(Messages messages) {
                this.messages = messages;
        }

        // ========== CUSTOM EXCEPTIONS ==========

        @ExceptionHandler(InvalidTokenException.class)
        public ResponseEntity<ApiResponse<Void>> handleInvalidToken(InvalidTokenException ex) {
                log.warn("InvalidTokenException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                .body(ApiResponse.unauthorized(messages.of(ex)));
        }

        @ExceptionHandler(BadCredentialsException.class)
        public ResponseEntity<ApiResponse<Void>> handleBadCredentials(BadCredentialsException ex) {
                log.warn("BadCredentialsException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                .body(ApiResponse.unauthorized(messages.get("error.auth.credentials.invalid")));
        }

        @ExceptionHandler(FileUploadException.class)
        public ResponseEntity<ApiResponse<Void>> handleFileUpload(FileUploadException ex) {
                log.warn("FileUploadException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.badRequest(messages.of(ex)));
        }

        @ExceptionHandler(ResourceNotFoundException.class)
        public ResponseEntity<ApiResponse<Void>> handleResourceNotFound(ResourceNotFoundException ex) {
                log.warn("ResourceNotFoundException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(ApiResponse.notFound(notFoundMessage(ex)));
        }

        @ExceptionHandler(DuplicateResourceException.class)
        public ResponseEntity<ApiResponse<Void>> handleDuplicateResource(DuplicateResourceException ex) {
                log.warn("DuplicateResourceException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(ApiResponse.conflict(duplicateMessage(ex)));
        }

        // Safety net: a unique key still blocks a value held by a soft-deleted row
        @ExceptionHandler(DataIntegrityViolationException.class)
        public ResponseEntity<ApiResponse<Void>> handleDataIntegrity(DataIntegrityViolationException ex) {
                log.warn("DataIntegrityViolationException: {}", ex.getMostSpecificCause().getMessage());
                return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(ApiResponse.conflict(messages.get("error.data.integrity")));
        }

        @ExceptionHandler(ConflictException.class)
        public ResponseEntity<ApiResponse<Void>> handleConflict(ConflictException ex) {
                log.warn("ConflictException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(ApiResponse.conflict(messages.of(ex)));
        }

        // Thrown by service-level rules (for example who may approve a request)
        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
                log.warn("AccessDeniedException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                                .body(ApiResponse.forbidden(accessDeniedMessage(ex)));
        }

        @ExceptionHandler(InvalidRequestException.class)
        public ResponseEntity<ApiResponse<Void>> handleInvalidRequest(InvalidRequestException ex) {
                log.warn("InvalidRequestException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.badRequest(messages.of(ex)));
        }

        // ========== SPRING MVC EXCEPTIONS ==========

        @ExceptionHandler(MethodArgumentTypeMismatchException.class)
        public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
                log.warn("MethodArgumentTypeMismatchException: parameter '{}' has invalid value '{}'",
                                ex.getName(), ex.getValue());
                String message = messages.get("error.request.typeMismatch", ex.getName(),
                                String.valueOf(ex.getValue()),
                                ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName()
                                                : messages.get("error.request.typeUnknown"));
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.badRequest(message));
        }

        @ExceptionHandler(HttpMessageNotReadableException.class)
        public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException ex) {
                log.warn("HttpMessageNotReadableException: {}", ex.getMessage());
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.badRequest(messages.get("error.request.bodyInvalid")));
        }

        @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
        public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
                log.warn("HttpRequestMethodNotSupportedException: method '{}' is not supported", ex.getMethod());
                String message = messages.get("error.request.methodNotSupported", ex.getMethod());
                return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                                .body(ApiResponse.ofError(405, message, "Method Not Allowed"));
        }

        @ExceptionHandler(NoHandlerFoundException.class)
        public ResponseEntity<ApiResponse<Void>> handleNoHandlerFound(NoHandlerFoundException ex) {
                log.warn("NoHandlerFoundException: endpoint not found '{}' '{}'",
                                ex.getHttpMethod(), ex.getRequestURL());
                String message = messages.get("error.request.endpointNotFound",
                                ex.getHttpMethod(), ex.getRequestURL());
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(ApiResponse.notFound(message));
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ApiResponse<Object>> handleValidationException(
                        MethodArgumentNotValidException ex) {

                List<String> errors = ex.getBindingResult()
                                .getFieldErrors()
                                .stream()
                                .map(this::formatFieldError)
                                .collect(Collectors.toList());

                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                                ApiResponse.badRequest(messages.get("error.validation.failed"), errors));
        }

        // Resource and field names are translated too, ids are passed as text (no "1,000" format)
        private String notFoundMessage(ResourceNotFoundException ex) {
                return messages.get("error.resource.notFound", messages.resourceName(ex.getResourceName()),
                                messages.fieldName(ex.getFieldName()), String.valueOf(ex.getFieldValue()));
        }

        private String duplicateMessage(DuplicateResourceException ex) {
                return messages.get("error.resource.duplicate", messages.resourceName(ex.getResourceName()),
                                messages.fieldName(ex.getFieldName()), String.valueOf(ex.getFieldValue()));
        }

        // Spring Security throws this with its own English text: use ours for that one only
        private String accessDeniedMessage(AccessDeniedException ex) {
                if (ex instanceof Localizable) {
                        return messages.of(ex);
                }
                return "Access Denied".equals(ex.getMessage()) ? messages.get("error.auth.forbidden")
                                : ex.getMessage();
        }

        private String formatFieldError(FieldError fieldError) {
                return fieldError.getField() + ": " + fieldError.getDefaultMessage();
        }

        // ========== CATCH-ALL ==========

        @ExceptionHandler(Exception.class)
        public ResponseEntity<ApiResponse<Void>> handleGeneral(Exception ex) {
                log.error("Unexpected exception: {}", ex.getMessage(), ex);
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                .body(ApiResponse.error(messages.get("error.internal")));
        }
}
