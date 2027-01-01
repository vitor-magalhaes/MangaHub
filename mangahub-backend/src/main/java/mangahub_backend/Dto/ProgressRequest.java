package mangahub_backend.Dto;

import jakarta.validation.constraints.Min;

// page começa em 0; read indica que o capítulo foi lido até ao fim
public record ProgressRequest(@Min(0) int page, boolean read) {
}
