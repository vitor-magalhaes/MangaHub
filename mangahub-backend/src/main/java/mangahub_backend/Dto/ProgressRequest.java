package mangahub_backend.Dto;

import java.time.Instant;

import jakarta.validation.constraints.Min;

// page começa em 0; read indica que o capítulo foi lido até ao fim.
// at só vem preenchido quando a leitura foi feita com o computador desligado.
public record ProgressRequest(@Min(0) int page, boolean read, Instant at) {
}
