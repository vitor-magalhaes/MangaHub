package mangahub_backend.Service;

import static mangahub_backend.Service.SuwayomiMapper.text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Dto.ProgressRequest;
import mangahub_backend.Dto.ReaderChapter;
import tools.jackson.databind.JsonNode;

@Service
public class ChapterService {

    private final SuwayomiClient client;

    public ChapterService(SuwayomiClient client) {
        this.client = client;
    }

    // Pede as páginas à extensão e prepara o capítulo para o leitor
    public ReaderChapter openChapter(int chapterId) {

        JsonNode result = client.fetchChapterPages(chapterId);
        JsonNode chapter = result.path("chapter");

        int mangaId = chapter.path("mangaId").asInt();
        int order = chapter.path("sourceOrder").asInt();

        List<String> pages = new ArrayList<>();
        for (int page = 0; page < result.path("pages").size(); page++) {
            pages.add("/api/manga/" + mangaId
                    + "/chapters/" + order + "/pages/" + page);
        }

        List<JsonNode> chapters = new ArrayList<>();
        client.getMangaChapters(mangaId)
                .path("chapters").path("nodes").forEach(chapters::add);

        Comparator<JsonNode> byOrder = Comparator.comparingInt(
                node -> node.path("sourceOrder").asInt());

        Integer previous = chapters.stream()
                .filter(node -> node.path("sourceOrder").asInt() < order)
                .max(byOrder).map(node -> node.path("id").asInt()).orElse(null);
        Integer next = chapters.stream()
                .filter(node -> node.path("sourceOrder").asInt() > order)
                .min(byOrder).map(node -> node.path("id").asInt()).orElse(null);

        return new ReaderChapter(
                chapterId,
                text(chapter, "name"),
                mangaId,
                text(chapter.path("manga"), "title"),
                pages,
                chapter.path("lastPageRead").asInt(0),
                chapter.path("isRead").asBoolean(false),
                previous,
                next);
    }

    // Devolve false quando o computador já ia mais à frente do que o telemóvel
    public boolean saveProgress(int chapterId, ProgressRequest progress) {

        if (progress.at() != null) {
            JsonNode current = client.getChapterProgress(chapterId);
            boolean ahead = current.path("isRead").asBoolean(false)
                    || (!progress.read()
                            && current.path("lastPageRead").asInt(0) > progress.page());
            if (ahead) {
                return false;
            }
        }

        client.updateChapterProgress(
                chapterId, progress.page(), progress.read());
        return true;
    }

    public void setRead(List<Integer> chapterIds, boolean read) {
        client.setChaptersRead(chapterIds, read);
    }

    public ResponseEntity<byte[]> getPage(int mangaId, int order, int page) {
        return SuwayomiMapper.image(client.getChapterPage(mangaId, order, page));
    }
}
