package org.andextech.login.shared.exception;

import java.util.Collections;
import java.util.Map;

public class BusinessException extends RuntimeException {

    private final String code;
    private final int httpStatus;
    private final Map<String, Object> details;

    public BusinessException(String code, String message, int httpStatus) {
        this(code, message, httpStatus, Collections.emptyMap());
    }

    public BusinessException(String code, String message, int httpStatus, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
        this.details = details == null ? Collections.emptyMap() : details;
    }

    public String getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public Map<String, Object> getDetails() {
        return details;
    }

    public static BusinessException badRequest(String code, String message) {
        return new BusinessException(code, message, 400);
    }

    public static BusinessException unauthorized(String code, String message) {
        return new BusinessException(code, message, 401);
    }

    public static BusinessException unauthorized(String code, String message, Map<String, Object> details) {
        return new BusinessException(code, message, 401, details);
    }

    public static BusinessException forbidden(String code, String message) {
        return new BusinessException(code, message, 403);
    }

    public static BusinessException forbidden(String code, String message, Map<String, Object> details) {
        return new BusinessException(code, message, 403, details);
    }

    public static BusinessException notFound(String code, String message) {
        return new BusinessException(code, message, 404);
    }

    public static BusinessException conflict(String code, String message) {
        return new BusinessException(code, message, 409);
    }

    public static BusinessException locked(String code, String message, Map<String, Object> details) {
        return new BusinessException(code, message, 423, details);
    }
}
