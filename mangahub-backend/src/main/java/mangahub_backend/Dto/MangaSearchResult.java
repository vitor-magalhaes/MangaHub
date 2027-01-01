package mangahub_backend.Dto;

import java.util.List;

public record MangaSearchResult(
        List<MangaSummary> mangas,
        boolean hasNextPage) {
}
