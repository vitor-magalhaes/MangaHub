package mangahub_backend.Dto;

import java.time.Instant;

public record Backup(String name, Instant at, long bytes) {
}
