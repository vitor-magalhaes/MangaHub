package mangahub_backend.Dto;

import java.time.Instant;

public record UpdateStatus(
        boolean running,
        int finished,
        int total,
        Instant lastCheckedAt) {
}
