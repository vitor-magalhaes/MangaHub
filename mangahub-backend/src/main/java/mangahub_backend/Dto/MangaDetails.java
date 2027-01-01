package mangahub_backend.Dto;

import java.util.List;

public record MangaDetails(
        int id,
        String title,
        String author,
        String artist,
        String description,
        List<String> genres,
        String status,
        String coverUrl,
        boolean inLibrary,
        Integer score) {
}
