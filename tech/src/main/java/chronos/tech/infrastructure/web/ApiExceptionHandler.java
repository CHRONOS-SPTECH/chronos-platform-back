package chronos.tech.infrastructure.web;

import chronos.tech.application.dto.ErrorResponseDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDTO> validation(MethodArgumentNotValidException e, HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage()).distinct()
                .collect(Collectors.joining("; "));
        return response(HttpStatus.BAD_REQUEST, message.isBlank() ? "Dados inválidos." : message, request);
    }

    @ExceptionHandler({ConstraintViolationException.class, HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponseDTO> invalidRequest(Exception e, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "Dados inválidos ou formato incompatível.", request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponseDTO> authentication(AuthenticationException e, HttpServletRequest request) {
        return response(HttpStatus.UNAUTHORIZED, "E-mail ou senha incorretos.", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponseDTO> conflict(DataIntegrityViolationException e, HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, "O registro conflita com dados existentes.", request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponseDTO> status(ResponseStatusException e, HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(e.getStatusCode().value());
        return response(status, e.getReason() == null ? status.getReasonPhrase() : e.getReason(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponseDTO> notFound(NoResourceFoundException e, HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, "Rota ou recurso não encontrado.", request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponseDTO> invalidArgument(IllegalArgumentException e, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, e.getMessage() == null ? "Dados inválidos." : e.getMessage(), request);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponseDTO> knownRuntime(RuntimeException e, HttpServletRequest request) {
        String message = e.getMessage() == null ? "Não foi possível concluir a solicitação." : e.getMessage();
        String normalized = message.toLowerCase(java.util.Locale.ROOT);
        if (normalized.contains("duplicad") || normalized.contains("já cadastr") || normalized.contains("ja cadastr")) {
            return response(HttpStatus.CONFLICT, message, request);
        }
        if (normalized.contains("não encontrado") || normalized.contains("nao encontrado")
                || normalized.contains("não encontrada") || normalized.contains("nao encontrada")) {
            return response(HttpStatus.NOT_FOUND, message, request);
        }
        return response(HttpStatus.INTERNAL_SERVER_ERROR, message, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDTO> unexpected(Exception e, HttpServletRequest request) {
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível concluir a solicitação.", request);
    }

    private ResponseEntity<ErrorResponseDTO> response(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ErrorResponseDTO(status.value(), message, request.getRequestURI(), Instant.now()));
    }
}
