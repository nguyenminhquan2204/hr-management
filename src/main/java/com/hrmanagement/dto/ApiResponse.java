package com.hrmanagement.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Wrapper class for all API responses.
 * Ensures a consistent format for both success and error cases.
 *
 * @param <T> Type of the data field
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    // ========== FIELDS ==========

    private int statusCode;
    private String message;

    // Only present on SUCCESS
    private T data;

    // Only present on ERROR
    private String error;

    // Only present on VALIDATION ERROR (multiple errors)
    private List<String> details;

    // ========== CONSTRUCTORS ==========

    public ApiResponse() {
    }

    // Constructor cho Success
    private ApiResponse(int statusCode, String message, T data) {
        this.statusCode = statusCode;
        this.message = message;
        this.data = data;
    }

    // Constructor cho Error
    private ApiResponse(int statusCode, String message, String error, List<String> details) {
        this.statusCode = statusCode;
        this.message = message;
        this.error = error;
        this.details = details;
    }

    // ========== SUCCESS METHODS ==========

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "Success", data);
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, message, data);
    }

    public static <T> ApiResponse<T> created(T data) {
        return new ApiResponse<>(201, "Created successfully", data);
    }

    public static <T> ApiResponse<T> created(String message, T data) {
        return new ApiResponse<>(201, message, data);
    }

    // ========== ERROR METHODS ==========

    public static <T> ApiResponse<T> notFound(String message) {
        return new ApiResponse<>(404, message, "Not Found", null);
    }

    public static <T> ApiResponse<T> badRequest(String message) {
        return new ApiResponse<>(400, message, "Bad Request", null);
    }

    public static <T> ApiResponse<T> badRequest(String message, List<String> details) {
        return new ApiResponse<>(400, message, "Bad Request", details);
    }

    public static <T> ApiResponse<T> conflict(String message) {
        return new ApiResponse<>(409, message, "Conflict", null);
    }

    public static <T> ApiResponse<T> unauthorized(String message) {
        return new ApiResponse<>(401, message, "Unauthorized", null);
    }

    public static <T> ApiResponse<T> forbidden(String message) {
        return new ApiResponse<>(403, message, "Forbidden", null);
    }

    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(500, message, "Internal Server Error", null);
    }

    public static <T> ApiResponse<T> of(int statusCode, String message, T data) {
        return new ApiResponse<>(statusCode, message, data);
    }

    public static <T> ApiResponse<T> ofError(int statusCode, String message, String error) {
        return new ApiResponse<>(statusCode, message, error, null);
    }

    // ========== GETTERS & SETTERS ==========

    public int getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(int statusCode) {
        this.statusCode = statusCode;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public List<String> getDetails() {
        return details;
    }

    public void setDetails(List<String> details) {
        this.details = details;
    }
}
