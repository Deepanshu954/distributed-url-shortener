package io.portfolio.urlshortener.common;

import io.portfolio.urlshortener.config.WebApp;
import io.portfolio.urlshortener.sharding.ShardUnavailableException;
import io.portfolio.urlshortener.shortener.AliasConflictException;
import io.portfolio.urlshortener.shortener.IdempotencyConflictException;
import io.portfolio.urlshortener.shortener.InfraUnavailableException;
import io.portfolio.urlshortener.shortener.NotFoundException;
import io.portfolio.urlshortener.shortener.UnauthorizedException;
import io.portfolio.urlshortener.shortener.ValidationException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Central exception → HTTP mapping. The body is always {@code {"error": "..."}}, except for a person
 * in a browser whose link does not exist ({@link #notFound}). Domain exceptions stay thin
 * RuntimeExceptions; status semantics live here in one place.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final MediaType PAGE = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

    private final ObjectProvider<WebApp> webApp;

    public GlobalExceptionHandler(ObjectProvider<WebApp> webApp) {
        this.webApp = webApp;
    }

    @ExceptionHandler({ValidationException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, String>> badRequest(Exception e) {
        String message = e instanceof ValidationException ? e.getMessage() : "malformed request";
        return body(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<Map<String, String>> unauthorized(UnauthorizedException e) {
        return body(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> illegalArgument(IllegalArgumentException e) {
        return body(HttpStatus.BAD_REQUEST, e.getMessage() != null ? e.getMessage() : "invalid argument");
    }

    /** A person who follows a dead link in a browser gets a page, if the web app is served from here. */
    @ExceptionHandler({NotFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<?> notFound(Exception e, HttpServletRequest request) {
        WebApp pages = webApp.getIfAvailable();
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        if (pages != null && accept != null && accept.contains(MediaType.TEXT_HTML_VALUE)
                && !request.getRequestURI().startsWith("/api/")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(PAGE).body(pages.notFoundPage());
        }
        return body(HttpStatus.NOT_FOUND, "not found");
    }

    @ExceptionHandler(AliasConflictException.class)
    public ResponseEntity<Map<String, String>> conflict(AliasConflictException e) {
        return body(HttpStatus.CONFLICT, e.getMessage());
    }

    /** 409 while the first request runs (retry shortly), 422 if the key belongs to another request. */
    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<Map<String, String>> idempotency(IdempotencyConflictException e) {
        return e.isRetryable()
                ? json(HttpStatus.CONFLICT).header(HttpHeaders.RETRY_AFTER, "1").body(Map.of("error", e.getMessage()))
                : body(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    /** 503, never 404: "we don't know" must not look like "it doesn't exist". */
    @ExceptionHandler({InfraUnavailableException.class, DataAccessException.class, TransactionException.class,
            ShardUnavailableException.class})
    public ResponseEntity<Map<String, String>> unavailable(Exception e) {
        log.warn("infrastructure unavailable: {}", e.getMessage());
        return body(HttpStatus.SERVICE_UNAVAILABLE, "service temporarily unavailable");
    }

    /**
     * Everything else. Spring's own request errors (wrong method, wrong content type, missing
     * parameter...) know their status and are the caller's fault; only the rest is ours.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> other(Exception e) {
        if (e instanceof ErrorResponse error) {
            HttpStatus status = HttpStatus.valueOf(error.getStatusCode().value());
            return json(status).headers(error.getHeaders())
                    .body(Map.of("error", status.getReasonPhrase().toLowerCase(Locale.ROOT)));
        }
        log.error("unhandled exception", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "internal error");
    }

    private static ResponseEntity<Map<String, String>> body(HttpStatus status, String message) {
        return json(status).body(Map.of("error", message));
    }

    /** The type is fixed: negotiating it would turn the 404 of a client that only accepts HTML into a 500. */
    private static ResponseEntity.BodyBuilder json(HttpStatus status) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON);
    }
}
