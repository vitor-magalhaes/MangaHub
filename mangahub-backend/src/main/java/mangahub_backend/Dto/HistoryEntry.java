package mangahub_backend.Dto;

import java.time.Instant;

public record HistoryEntry(
        int chapterId,
        String chapterName,
        int mangaId,
        String mangaTitle,
        String coverUrl,
        Instant readAt) {
}
