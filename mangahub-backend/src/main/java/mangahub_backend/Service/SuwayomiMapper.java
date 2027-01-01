package mangahub_backend.Service;

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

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
}
