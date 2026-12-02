package lemon.qrordersystem.exception;

import jakarta.servlet.http.HttpServletRequest;
import lemon.qrordersystem.dto.ApiErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = {"lemon.qrordersystem.controller.user.api", "lemon.qrordersystem.controller.admin.api"})
public class UserApiExceptionHandler {
    @ExceptionHandler(ItemSoldOutException.class)
    public ResponseEntity<ApiErrorResponse> handleSoldOut(ItemSoldOutException ex, HttpServletRequest req) {
        return json(ErrorCode.SOLD_OUT, ex.getMessage(), req);
    }

    @ExceptionHandler({ItemNotFoundException.class, CategoryNotFoundException.class,
            OrderNotFoundException.class, CartItemNotFoundException.class})
    public ResponseEntity<ApiErrorResponse> handleNotFound(BusinessException ex, HttpServletRequest req) {
        return json(ErrorCode.NOT_FOUND, ex.getMessage(), req);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest req) {
        return json(ex.getErrorCode(), ex.getMessage(), req);
    }

    @ExceptionHandler({IllegalStateException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<ApiErrorResponse> handleConflict(Exception ex, HttpServletRequest req) {
        return json(ErrorCode.CONFLICT, ErrorCode.CONFLICT.getDefaultMessage(), req);
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, IllegalArgumentException.class})
    public ResponseEntity<ApiErrorResponse> handleInvalidRequest(Exception ex, HttpServletRequest req) {
        return json(ErrorCode.BAD_REQUEST, "요청 필드와 값이 올바르지 않습니다.", req);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleBadJson(Exception ex, HttpServletRequest req) {
        return json(ErrorCode.BAD_REQUEST, "요청 본문(JSON)이 올바르지 않습니다.", req);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        var builder = ResponseEntity.status(ErrorCode.METHOD_NOT_ALLOWED.getStatus());
        var methods = ex.getSupportedHttpMethods();
        if (methods != null) builder.allow(methods.toArray(org.springframework.http.HttpMethod[]::new));
        return builder.body(ApiErrorResponse.of(ErrorCode.METHOD_NOT_ALLOWED,
                ErrorCode.METHOD_NOT_ALLOWED.getDefaultMessage(), req.getRequestURI()));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMediaType(Exception ex, HttpServletRequest req) {
        return json(ErrorCode.UNSUPPORTED_MEDIA_TYPE, ErrorCode.UNSUPPORTED_MEDIA_TYPE.getDefaultMessage(), req);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("[API] unexpected error. path={}", req.getRequestURI(), ex);
        return json(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.getDefaultMessage(), req);
    }

    private ResponseEntity<ApiErrorResponse> json(ErrorCode code, String message, HttpServletRequest req) {
        return ResponseEntity.status(code.getStatus()).body(ApiErrorResponse.of(code, message, req.getRequestURI()));
    }
}
