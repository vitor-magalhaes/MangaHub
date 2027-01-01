package mangahub_backend.Service;

import static mangahub_backend.Service.SuwayomiMapper.text;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Dto.OfflinePlan;
import mangahub_backend.Dto.PhoneReport;
import mangahub_backend.Dto.PhoneSync;
import tools.jackson.databind.JsonNode;

@Service
public class OfflineService {

    private static final int MAX_PER_MANGA = 10;

    // Sem notícias durante este tempo, o telemóvel já não está a guardar
    private static final Duration REPORT_TIMEOUT = Duration.ofMinutes(2);

    private final SuwayomiClient client;
    private volatile PhoneSync lastSync = new PhoneSync(0, 0, false, null);

    public OfflineService(SuwayomiClient client) {
        this.client = client;
    }

    private record Candidate(JsonNode manga, long lastReadAt, List<JsonNode> next) {
    }

    // Primeiro o próximo capítulo de cada manga, depois o segundo, e assim
    // por diante, para o espaço chegar a todos. À frente vão os mangas lidos
    // há menos tempo.
    public OfflinePlan getPlan() {

        List<Candidate> candidates = new ArrayList<>();
        for (JsonNode manga : client.getLibraryWithChapters()) {
            Candidate candidate = toCandidate(manga);
            if (!candidate.next().isEmpty()) {
                candidates.add(candidate);
            }
        }
        candidates.sort(Comparator.comparingLong(Candidate::lastReadAt).reversed());

        List<OfflinePlan.Item> chapters = new ArrayList<>();
        for (int round = 0; round < MAX_PER_MANGA; round++) {
            for (Candidate candidate : candidates) {
                if (round < candidate.next().size()) {
                    JsonNode chapter = candidate.next().get(round);
                    chapters.add(new OfflinePlan.Item(
                            candidate.manga().path("id").asInt(),
                            chapter.path("sourceOrder").asInt(),
                            SuwayomiMapper.toChapter(chapter)));
                }
            }
        }

        List<OfflinePlan.Manga> mangas = candidates.stream()
                .map(candidate -> new OfflinePlan.Manga(
                        SuwayomiMapper.toDetails(candidate.manga()),
                        text(candidate.manga().path("source"), "displayName"),
                        candidate.lastReadAt() > 0
                                ? Instant.ofEpochSecond(candidate.lastReadAt())
                                : null))
                .toList();

        return new OfflinePlan(mangas, chapters);
    }

    // Os próximos capítulos são os que vêm depois do último lido
    private static Candidate toCandidate(JsonNode manga) {

        long lastReadAt = 0;
        int lastRead = Integer.MIN_VALUE;
        List<JsonNode> unread = new ArrayList<>();

        for (JsonNode chapter : manga.path("chapters").path("nodes")) {
            lastReadAt = Math.max(lastReadAt, chapter.path("lastReadAt").asLong(0));
            if (chapter.path("isRead").asBoolean(false)) {
                lastRead = Math.max(lastRead, chapter.path("sourceOrder").asInt());
            } else {
                unread.add(chapter);
            }
        }

        int after = lastRead;
        List<JsonNode> next = unread.stream()
                .filter(chapter -> chapter.path("sourceOrder").asInt() > after)
                .sorted(Comparator.comparingInt(
                        chapter -> chapter.path("sourceOrder").asInt()))
                .limit(MAX_PER_MANGA)
                .toList();

        return new Candidate(manga, lastReadAt, next);
    }

    public void report(PhoneReport report) {
        lastSync = new PhoneSync(
                report.saved(), report.bytes(), report.syncing(), Instant.now());
    }

    public PhoneSync getLastSync() {
        PhoneSync sync = lastSync;
        boolean stale = sync.at() == null
                || sync.at().isBefore(Instant.now().minus(REPORT_TIMEOUT));

        return stale && sync.syncing()
                ? new PhoneSync(sync.saved(), sync.bytes(), false, sync.at())
                : sync;
    }
}
