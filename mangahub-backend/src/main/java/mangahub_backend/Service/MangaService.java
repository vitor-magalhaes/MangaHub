package mangahub_backend.Service;

import static mangahub_backend.Service.SuwayomiMapper.coverUrl;
import static mangahub_backend.Service.SuwayomiMapper.text;

import java.text.Collator;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Dto.Chapter;
import mangahub_backend.Dto.HistoryEntry;
import mangahub_backend.Dto.HistoryPage;
import mangahub_backend.Dto.LibraryManga;
import mangahub_backend.Dto.MangaDetails;
import mangahub_backend.Dto.MangaSearchResult;
import mangahub_backend.Dto.MangaSummary;
import mangahub_backend.Dto.Source;
import mangahub_backend.Exception.MangaNotFoundException;
import tools.jackson.databind.JsonNode;

// Converte as respostas do Suwayomi para o formato do MangaHub
@Service
public class MangaService {

    // O score é guardado nos metadados do manga no Suwayomi
    private static final String SCORE_KEY = "mangahub_score";

    private static final int HISTORY_PAGE_SIZE = 50;

    // Fonte interna do Suwayomi para ficheiros locais; não é uma extensão
    private static final String LOCAL_SOURCE_ID = "0";

    private final SuwayomiClient client;
    private final List<String> englishOnlyExtensions;

    public MangaService(
            SuwayomiClient client,
            @Value("${mangahub.english-only-extensions}")
            List<String> englishOnlyExtensions) {

        this.client = client;
        this.englishOnlyExtensions = englishOnlyExtensions;
    }

    public MangaSearchResult search(String sourceId, String query, int page) {

        JsonNode result = client.searchManga(sourceId, query, page);

        List<MangaSummary> mangas = new ArrayList<>();

        for (JsonNode manga : result.path("mangas")) {
            mangas.add(new MangaSummary(
                    manga.path("id").asInt(),
                    text(manga, "title"),
                    coverUrl(manga),
                    manga.path("inLibrary").asBoolean(false)
            ));
        }

        return new MangaSearchResult(
                mangas, result.path("hasNextPage").asBoolean(false));
    }

    public List<Source> getSources() {

        List<Source> sources = new ArrayList<>();

        for (JsonNode source : client.getSources()) {
            String id = source.path("id").asString("");
            String name = source.path("name").asString("");
            String language = source.path("lang").asString("");

            boolean hidden = id.equals(LOCAL_SOURCE_ID)
                    || (englishOnlyExtensions.contains(name)
                            && !language.equals("en"));

            if (!hidden) {
                sources.add(new Source(id, name, language));
            }
        }

        sources.sort(Comparator.comparing(Source::name)
                .thenComparing(Source::language));

        return sources;
    }

    // Devolve a biblioteca por ordem alfabética
    public List<LibraryManga> getLibrary() {

        List<LibraryManga> mangas = new ArrayList<>();

        for (JsonNode manga : client.getLibrary()) {
            mangas.add(new LibraryManga(
                    manga.path("id").asInt(),
                    manga.path("title").asString(""),
                    coverUrl(manga),
                    text(manga.path("source"), "displayName"),
                    manga.path("unreadCount").asInt(0)));
        }

        mangas.sort(Comparator.comparing(
                LibraryManga::title, Collator.getInstance()));

        return mangas;
    }

    public HistoryPage getHistory(int page) {

        int offset = (Math.max(page, 1) - 1) * HISTORY_PAGE_SIZE;
        JsonNode result = client.getHistory(HISTORY_PAGE_SIZE, offset);

        List<HistoryEntry> entries = new ArrayList<>();

        for (JsonNode chapter : result.path("nodes")) {
            JsonNode manga = chapter.path("manga");

            entries.add(new HistoryEntry(
                    chapter.path("id").asInt(),
                    text(chapter, "name"),
                    manga.path("id").asInt(),
                    text(manga, "title"),
                    coverUrl(manga),
                    // Ao contrário de uploadDate, esta data vem em segundos
                    Instant.ofEpochSecond(
                            chapter.path("lastReadAt").asLong(0))));
        }

        return new HistoryPage(entries,
                result.path("pageInfo").path("hasNextPage").asBoolean(false));
    }

    public MangaDetails getMangaDetails(int mangaId) {

        JsonNode manga = requireManga(client.getMangaDetails(mangaId), mangaId);

        // Na primeira visita, os detalhes ainda não foram carregados
        if (!manga.path("initialized").asBoolean(false)) {
            return fetchMangaDetails(mangaId);
        }

        return toDetails(manga);
    }

    public MangaDetails fetchMangaDetails(int mangaId) {
        client.fetchMangaDetails(mangaId);
        return toDetails(
                requireManga(client.getMangaDetails(mangaId), mangaId));
    }

    // score a null remove a classificação
    public void setScore(int mangaId, Integer score) {

        JsonNode manga = requireManga(client.getMangaDetails(mangaId), mangaId);

        if (score != null) {
            client.setMangaMeta(mangaId, SCORE_KEY, score.toString());
        } else if (score(manga) != null) {
            client.deleteMangaMeta(mangaId, SCORE_KEY);
        }
    }

    // Devolve os capítulos do mais recente para o mais antigo
    public List<Chapter> getMangaChapters(int mangaId) {

        JsonNode manga = requireManga(client.getMangaChapters(mangaId), mangaId);

        // Se não existirem capítulos guardados, carregá-los da extensão
        if (manga.path("chapters").path("nodes").isEmpty()) {
            client.fetchMangaChapters(mangaId);
            manga = requireManga(client.getMangaChapters(mangaId), mangaId);
        }

        List<JsonNode> nodes = new ArrayList<>();
        manga.path("chapters").path("nodes").forEach(nodes::add);

        nodes.sort(Comparator.comparingInt(
                (JsonNode node) -> node.path("sourceOrder").asInt(0)).reversed());

        return nodes.stream().map(MangaService::toChapter).toList();
    }

    public ResponseEntity<byte[]> getCover(int mangaId) {
        return SuwayomiMapper.image(client.getMangaCover(mangaId));
    }

    private static JsonNode requireManga(JsonNode manga, int mangaId) {
        if (manga.isMissingNode() || manga.isNull()) {
            throw new MangaNotFoundException(mangaId);
        }
        return manga;
    }

    private static MangaDetails toDetails(JsonNode manga) {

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

    private static Chapter toChapter(JsonNode chapter) {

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

    private static Integer score(JsonNode manga) {
        for (JsonNode meta : manga.path("meta")) {
            if (meta.path("key").asString("").equals(SCORE_KEY)) {
                return Integer.valueOf(meta.path("value").asString());
            }
        }
        return null;
    }
}
