package mangahub_backend.Dto;

import jakarta.validation.constraints.Min;

// Enviado pela app Android enquanto guarda capítulos
public record PhoneReport(
        @Min(0) int saved, @Min(0) long bytes, boolean syncing) {
}
