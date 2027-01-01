package mangahub_backend.Dto;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// Leitura feita desde o último envio; reread indica que acabou uma releitura.
// at só vem preenchido quando o computador estava desligado.
public record ReadingRequest(
        int mangaId,
        @Min(0) @Max(3600) int seconds,
        @Min(0) @Max(2000) int pages,
        boolean reread,
        Instant at) {
}
