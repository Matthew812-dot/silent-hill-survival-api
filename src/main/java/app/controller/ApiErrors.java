package app.controller;

import java.util.Map;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
    private static final System.Logger LOG = System.getLogger(ApiErrors.class.getName());

    @ExceptionHandler(BadRequestException.class)
    ResponseEntity<Map<String, String>> badRequest(BadRequestException error) {
        return ResponseEntity.badRequest().body(Map.of("error", error.getMessage()));
    }

    @ExceptionHandler(InvalidParameterException.class)
    ResponseEntity<Map<String, String>> invalidParameter(InvalidParameterException error) {
        return ResponseEntity.status(error.getErrorCode()).body(Map.of("error", "Invalid request parameters"));
    }

    @ExceptionHandler(RequestBody.TooLargeException.class)
    ResponseEntity<Map<String, String>> tooLarge(RequestBody.TooLargeException error) {
        return ResponseEntity.status(413)
                .header(HttpHeaders.CONNECTION, "close")
                .body(Map.of("error", error.getMessage()));
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    ResponseEntity<Void> notAcceptable(HttpMediaTypeNotAcceptableException error) {
        return ResponseEntity.status(error.getStatusCode()).headers(error.getHeaders()).build();
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, String>> handle(Exception error) {
        if (error instanceof ErrorResponse response && response.getStatusCode().is4xxClientError()) {
            String message = switch (response.getStatusCode().value()) {
                case 404 -> "Route not found";
                case 405 -> "Method not allowed";
                default -> "Invalid request";
            };
            if (error instanceof ResponseStatusException status && status.getReason() != null) {
                message = status.getReason();
            }
            return ResponseEntity.status(response.getStatusCode())
                    .headers(response.getHeaders())
                    .body(Map.of("error", message));
        }

        LOG.log(System.Logger.Level.ERROR, "Request failed", error);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Internal server error"));
    }
}
