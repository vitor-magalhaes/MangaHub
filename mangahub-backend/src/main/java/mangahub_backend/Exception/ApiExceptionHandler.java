package mangahub_backend.Exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

import mangahub_backend.Dto.ApiError;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MangaNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(MangaNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(HttpClientErrorException.NotFound.class)
    public ResponseEntity<ApiError> handleMissingResource(
            HttpClientErrorException.NotFound e) {

        return error(HttpStatus.NOT_FOUND, "Recurso não encontrado.");
    }

    @ExceptionHandler(SuwayomiException.class)
    public ResponseEntity<ApiError> handleSuwayomiError(SuwayomiException e) {
        log.warn("O Suwayomi devolveu um erro: {}", e.getMessage());
        return error(HttpStatus.BAD_GATEWAY, e.getMessage());
    }

    @ExceptionHandler(BackupException.class)
    public ResponseEntity<ApiError> handleBackupError(BackupException e) {
        log.warn("Cópia de segurança", e);
        return error(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    // Suwayomi desligado ou inacessível
    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<ApiError> handleUnavailable(ResourceAccessException e) {
        log.warn("Suwayomi inacessível: {}", e.getMessage());
        return error(HttpStatus.SERVICE_UNAVAILABLE,
                "O Suwayomi não está disponível. Confirma que está ligado.");
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<ApiError> handleBadResponse(RestClientException e) {
        log.warn("Resposta inesperada do Suwayomi", e);
        return error(HttpStatus.BAD_GATEWAY,
                "O Suwayomi devolveu uma resposta inesperada.");
    }

    // O tipo é explícito porque os pedidos de capas não aceitam JSON
    private static ResponseEntity<ApiError> error(
            HttpStatus status, String message) {

        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(message));
    }
}
