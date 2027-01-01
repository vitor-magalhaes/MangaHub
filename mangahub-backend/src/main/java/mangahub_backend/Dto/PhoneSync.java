package mangahub_backend.Dto;

import java.time.Instant;

// at é null enquanto nenhum telemóvel tiver guardado capítulos
public record PhoneSync(int saved, long bytes, boolean syncing, Instant at) {
}
