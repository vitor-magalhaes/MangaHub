package mangahub_backend.Dto;

import java.time.Instant;
import java.util.List;

public record UpdatedManga(
        int id,
        String title,
        String coverUrl,
        Instant updatedAt,
        List<UpdatedChapter> chapters) {
}
