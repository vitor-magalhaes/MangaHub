package mangahub_backend.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import mangahub_backend.Dto.Chapter;
import mangahub_backend.Dto.MangaDetails;
import tools.jackson.databind.JsonNode;

// Conversões comuns aos vários serviços
final class SuwayomiMapper {

    // O score é guardado nos metadados do manga no Suwayomi
    static final String SCORE_KEY = "mangahub_score";

    private SuwayomiMapper() {
    }

    // O endereço aponta para o nosso backend, nunca para o Suwayomi
    static String coverUrl(JsonNode manga) {
        return manga.hasNonNull("thumbnailUrl")
                ? "/api/manga/" + manga.path("id").asInt() + "/cover"
                : null;
    }

    // Devolve null quando o campo não existe ou está vazio
    static String text(JsonNode node, String field) {
        String value = node.path(field).asString("");
        return value.isBlank() ? null : value;
    }

    static Integer score(JsonNode manga) {
        for (JsonNode meta : manga.path("meta")) {
            if (meta.path("key").asString("").equals(SCORE_KEY)) {
                return Integer.valueOf(meta.path("value").asString());
            }
        }
        return null;
    }

    static ResponseEntity<byte[]> image(ResponseEntity<byte[]> source) {

        MediaType contentType = source.getHeaders().getContentType();

        return ResponseEntity.ok()
                .contentType(contentType != null
                        ? contentType
                        : MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)))
                .body(source.getBody());
    }

    static MangaDetails toDetails(JsonNode manga) {

        List<String> genres = new ArrayList<>();
        manga.path("genre").forEach(genre -> genres.add(genre.asString()));

        return new MangaDetails(
                manga.path("id").asInt(),
                text(manga, "title"),
                text(manga, "author"),
                text(manga, "artist"),
                text(manga, "description"),
                genres,
                text(manga, "status"),
                coverUrl(manga),
                manga.path("inLibrary").asBoolean(false),
                score(manga)
        );
    }

    static Chapter toChapter(JsonNode chapter) {

        // O Suwayomi envia a data em milissegundos, como texto
        long uploadDate = chapter.path("uploadDate").asLong(0);

        return new Chapter(
                chapter.path("id").asInt(),
                text(chapter, "name"),
                chapter.path("chapterNumber").asDouble(-1),
                text(chapter, "scanlator"),
                uploadDate > 0 ? Instant.ofEpochMilli(uploadDate) : null,
                chapter.path("isRead").asBoolean(false),
                chapter.path("isDownloaded").asBoolean(false),
                chapter.path("lastPageRead").asInt(0)
        );
    }
}
