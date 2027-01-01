package mangahub_backend.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import mangahub_backend.Client.SuwayomiClient;
import tools.jackson.databind.ObjectMapper;

class OfflineServiceTests {

    private final SuwayomiClient client = mock(SuwayomiClient.class);

    // Capítulos com id = manga * 100 + ordem; read diz quantos já foram lidos
    private static Map<String, Object> manga(int id, int total, int read, long lastReadAt) {
        List<Object> chapters = new ArrayList<>();
        for (int order = total; order >= 1; order--) {
            chapters.add(Map.of("id", id * 100 + order, "name", "Ch. " + order,
                    "sourceOrder", order, "isRead", order <= read,
                    "lastReadAt", String.valueOf(order == read ? lastReadAt : 0)));
        }
        return Map.of("id", id, "title", "Manga " + id,
                "chapters", Map.of("nodes", chapters));
    }

    @Test
    void nextChapterOfEveryMangaComesBeforeSecondOnes() {
        when(client.getLibraryWithChapters()).thenReturn(new ObjectMapper().valueToTree(
                List.of(manga(1, 3, 0, 0), manga(2, 5, 2, 100),
                        manga(3, 4, 4, 300), manga(4, 2, 1, 200))));

        var plan = new OfflineService(client).getPlan();

        // O manga 3 está em dia; o 1 nunca foi aberto, por isso fica para o fim
        assertEquals(List.of(402, 203, 101, 204, 102, 205, 103),
                plan.chapters().stream().map(item -> item.chapter().id()).toList());
        assertEquals(List.of(4, 2, 1),
                plan.mangas().stream().map(manga -> manga.details().id()).toList());
    }
}
