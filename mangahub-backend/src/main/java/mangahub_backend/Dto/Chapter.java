package mangahub_backend.Dto;

import java.time.Instant;

// uploadedAt é null quando a extensão não indica a data
public record Chapter(
        int id,
        String name,
        double number,
        String scanlator,
        Instant uploadedAt,
        boolean read,
        boolean downloaded,
        int lastPageRead) {
}
