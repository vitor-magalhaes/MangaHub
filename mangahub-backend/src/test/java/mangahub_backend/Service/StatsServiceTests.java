package mangahub_backend.Service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Dto.Stats;
import tools.jackson.databind.ObjectMapper;

class StatsServiceTests {

    private static final ObjectMapper JSON = new ObjectMapper();

    @TempDir
    Path dataDir;

    private final SuwayomiClient client = mock(SuwayomiClient.class);

    private static long at(LocalDate day, int hour) {
        return day.atTime(hour, 0).atZone(ZoneId.systemDefault()).toEpochSecond();
    }

    private static Map<String, Object> read(int mangaId, long second) {
        return Map.of("id", 0, "mangaId", mangaId, "lastReadAt", String.valueOf(second));
    }

    private static Map<String, Object> manga(
            int id, boolean inLibrary, int unread, Integer score, String... genres) {

        return Map.of("id", id, "title", "Manga " + id, "genre", genres,
                "thumbnailUrl", "/x", "inLibrary", inLibrary, "unreadCount", unread,
                "source", Map.of("displayName", "Fonte"),
                "meta", score == null ? List.of() : List.of(
                        Map.of("key", "mangahub_score", "value", score.toString())));
    }

    private Stats stats(List<?> reads, List<?> mangas) {
        when(client.getReadChapters()).thenReturn(JSON.valueToTree(reads));
        when(client.getAllMangas()).thenReturn(JSON.valueToTree(mangas));
        return new StatsService(client, new ReadingLog(dataDir.toString(), JSON))
                .getStats();
    }

    @Test
    void bulkAndUndatedReadsCountOnlyForTotals() {
        long bulk = at(LocalDate.of(2025, 3, 1), 10);
        Stats stats = stats(
                List.of(read(1, 0), read(1, bulk), read(1, bulk), read(1, bulk),
                        read(2, at(LocalDate.of(2025, 5, 5), 23))),
                List.of(manga(1, true, 0, null, "Action", "Manga"),
                        manga(2, true, 4, null, "action", "Drama"),
                        manga(3, true, 9, null), manga(4, false, 9, null)));

        assertEquals(new Stats.Totals(5, 4, 2, 1, 1, 1), stats.totals());
        assertEquals(1, stats.years().size());
        assertEquals(1, stats.years().getFirst().chapters());
        assertEquals(5, stats.years().getFirst().busiestMonth());
        assertEquals(1, stats.hours()[23]);
        assertEquals(List.of(new Stats.Count("Action", 5), new Stats.Count("Drama", 1)),
                stats.genres());
        assertEquals(List.of(2), stats.forgotten().stream().map(Stats.Forgotten::id).toList());
    }

    @Test
    void streakStaysAliveUntilAFullDayIsMissed() {
        LocalDate today = LocalDate.now();
        List<Object> mangas = List.of(manga(1, true, 0, null));

        Stats alive = stats(List.of(read(1, at(today.minusDays(1), 9)),
                read(1, at(today.minusDays(2), 9)), read(1, at(today.minusDays(9), 9)),
                read(1, at(today.minusDays(10), 9)), read(1, at(today.minusDays(11), 9))),
                mangas);
        assertEquals(new Stats.Streak(2, 3, 5), alive.streak());

        Stats lost = stats(List.of(read(1, at(today.minusDays(2), 9))), mangas);
        assertEquals(new Stats.Streak(0, 1, 1), lost.streak());
    }

    @Test
    void scoresNeedTwoMangasToRankAGenre() {
        Stats.Scores scores = stats(List.of(), List.of(
                manga(1, true, 0, 10, "Drama", "Action"),
                manga(2, true, 0, 7, "Drama"))).scores();

        assertEquals(8.5, scores.average());
        assertArrayEquals(new int[] {0, 0, 0, 0, 0, 0, 1, 0, 0, 1}, scores.distribution());
        assertEquals(List.of(new Stats.GenreScore("Drama", 8.5, 2)), scores.genres());
    }

    @Test
    void chaptersReadOfflineKeepTheTimeFromThePhone() {
        long sync = at(LocalDate.of(2025, 6, 10), 9);
        ReadingLog log = new ReadingLog(dataDir.toString(), JSON);
        List<Map<String, Object>> reads = new java.util.ArrayList<>();

        // Três capítulos enviados no mesmo segundo pareceriam marcados em bloco
        for (int id = 1; id <= 3; id++) {
            reads.add(Map.of("id", id, "mangaId", 1, "lastReadAt", String.valueOf(sync)));
            log.add(new ReadingLog.Entry(Instant.ofEpochSecond(
                    at(LocalDate.of(2025, 6, 9), 20 + id)), 0, id, 0, 0, false, true));
        }

        Stats stats = stats(reads, List.of(manga(1, true, 0, null)));

        assertEquals(Map.of(LocalDate.of(2025, 6, 9), 3),
                stats.years().getFirst().days());
        assertEquals(0, stats.reading().secondsByDay().size());
    }

    @Test
    void readingLogIsSummedByDay() {
        ReadingLog log = new ReadingLog(dataDir.toString(), JSON);
        Instant now = Instant.now();
        log.add(new ReadingLog.Entry(now, 1, 2, 60, 5, false, false));
        log.add(new ReadingLog.Entry(now, 1, 2, 30, 4, true, null));

        Stats.Reading reading = stats(List.of(), List.of()).reading();

        assertEquals(LocalDate.now(), reading.since());
        assertEquals(90, reading.seconds());
        assertEquals(9, reading.pages());
        assertEquals(1, reading.rereads());
    }
}
