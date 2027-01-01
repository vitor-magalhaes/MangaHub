package mangahub_backend.Service;

import static mangahub_backend.Service.SuwayomiMapper.coverUrl;
import static mangahub_backend.Service.SuwayomiMapper.text;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Dto.UpdateStatus;
import mangahub_backend.Dto.UpdatedChapter;
import mangahub_backend.Dto.UpdatedManga;
import tools.jackson.databind.JsonNode;

@Service
public class UpdateService {

    private static final int MAX_CHAPTERS = 200;

    private final SuwayomiClient client;

    public UpdateService(SuwayomiClient client) {
        this.client = client;
    }

    // Agrupa por manga os capítulos encontrados mais recentemente
    public List<UpdatedManga> getUpdates() {

        Map<Integer, UpdatedManga> mangas = new LinkedHashMap<>();

        for (JsonNode chapter : client.getRecentChapters(MAX_CHAPTERS)) {
            JsonNode manga = chapter.path("manga");
            long fetchedAt = chapter.path("fetchedAt").asLong(0);

            // Os capítulos que já existiam ao adicionar o manga não são novos
            if (fetchedAt <= manga.path("inLibraryAt").asLong(0)) {
                continue;
            }

            // O primeiro capítulo de cada manga é o mais recente
            mangas.computeIfAbsent(manga.path("id").asInt(),
                    id -> new UpdatedManga(
                            id,
                            text(manga, "title"),
                            coverUrl(manga),
                            Instant.ofEpochSecond(fetchedAt),
                            new ArrayList<>()))
                    .chapters().add(new UpdatedChapter(
                            chapter.path("id").asInt(),
                            text(chapter, "name"),
                            chapter.path("isRead").asBoolean(false)));
        }

        return List.copyOf(mangas.values());
    }

    public void checkForUpdates() {
        client.updateLibrary();
    }

    public UpdateStatus getStatus() {

        JsonNode data = client.getUpdateStatus();
        JsonNode jobs = data.path("libraryUpdateStatus").path("jobsInfo");
        long lastCheck = data.path("lastUpdateTimestamp")
                .path("timestamp").asLong(0);

        return new UpdateStatus(
                jobs.path("isRunning").asBoolean(false),
                jobs.path("finishedJobs").asInt(0),
                jobs.path("totalJobs").asInt(0),
                lastCheck > 0 ? Instant.ofEpochMilli(lastCheck) : null);
    }
}
