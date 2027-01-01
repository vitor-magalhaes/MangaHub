package mangahub_backend.Dto;

import java.time.Instant;
import java.util.List;

// O que o telemóvel deve guardar, do mais para o menos importante
public record OfflinePlan(List<Manga> mangas, List<Item> chapters) {

    public record Manga(
            MangaDetails details, String sourceName, Instant lastReadAt) {
    }

    // order é usado nos endereços das páginas
    public record Item(int mangaId, int order, Chapter chapter) {
    }
}
