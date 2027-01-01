package mangahub_backend.Service;

import static mangahub_backend.Service.SuwayomiMapper.coverUrl;
import static mangahub_backend.Service.SuwayomiMapper.score;
import static mangahub_backend.Service.SuwayomiMapper.text;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Dto.Stats;
import tools.jackson.databind.JsonNode;

@Service
public class StatsService {

    // Ninguém lê 3 capítulos no mesmo segundo: foram marcados em bloco
    private static final int BULK_SIZE = 3;

    private static final Duration FORGOTTEN_AFTER = Duration.ofDays(60);
    private static final int MAX_FORGOTTEN = 12;
    private static final int MAX_BARS = 8;
    private static final int MIN_SCORED_PER_GENRE = 2;

    // As extensões misturam o formato com os géneros
    private static final Set<String> FORMATS = Set.of(
            "manga", "manhwa", "manhua", "webtoon", "comic", "one shot",
            "oneshot", "doujinshi", "long strip", "full color");

    private final SuwayomiClient client;
    private final ReadingLog readingLog;
    private final ZoneId zone = ZoneId.systemDefault();

    public StatsService(SuwayomiClient client, ReadingLog readingLog) {
        this.client = client;
        this.readingLog = readingLog;
    }

    private record Manga(
            int id, String title, String coverUrl, String source,
            List<String> genres, boolean inLibrary, int unread,
            Integer score) {
    }

    private record Read(int mangaId, long second) {
    }

    private record DatedRead(int mangaId, ZonedDateTime at) {
    }

    public Stats getStats() {

        // Para o que foi lido sem o computador, vale a hora do telemóvel
        List<ReadingLog.Entry> log = readingLog.getAll();
        Map<Integer, Long> finishedAt = new HashMap<>();
        for (ReadingLog.Entry entry : log) {
            if (entry.isFinish()) {
                finishedAt.put(entry.chapterId(), entry.at().getEpochSecond());
            }
        }

        List<Read> reads = new ArrayList<>();
        for (JsonNode chapter : client.getReadChapters()) {
            reads.add(new Read(chapter.path("mangaId").asInt(),
                    finishedAt.getOrDefault(chapter.path("id").asInt(),
                            chapter.path("lastReadAt").asLong(0))));
        }

        Map<Integer, Integer> readsByManga = new HashMap<>();
        reads.forEach(read -> readsByManga.merge(read.mangaId(), 1, Integer::sum));

        Map<Integer, Manga> mangas = new HashMap<>();
        for (JsonNode node : client.getAllMangas()) {
            Manga manga = toManga(node);
            if (manga.inLibrary() || manga.score() != null
                    || readsByManga.containsKey(manga.id())) {
                mangas.put(manga.id(), manga);
            }
        }

        List<DatedRead> dated = onlyIndividualReads(reads);

        return new Stats(
                totals(reads.size(), dated.size(), readsByManga, mangas),
                streak(dated),
                years(dated, mangas),
                histogram(dated, 24, read -> read.at().getHour()),
                histogram(dated, 7, read -> read.at().getDayOfWeek().ordinal()),
                genres(readsByManga, mangas),
                sources(readsByManga, mangas),
                scores(mangas),
                forgotten(reads, mangas),
                reading(log));
    }

    private static Manga toManga(JsonNode node) {

        // A mesma palavra pode vir com maiúsculas diferentes
        Map<String, String> genres = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (JsonNode genre : node.path("genre")) {
            String name = genre.asString("").strip();
            if (!name.isEmpty() && !FORMATS.contains(name.toLowerCase())) {
                genres.putIfAbsent(name, name);
            }
        }

        return new Manga(
                node.path("id").asInt(),
                text(node, "title"),
                coverUrl(node),
                text(node.path("source"), "displayName"),
                List.copyOf(genres.values()),
                node.path("inLibrary").asBoolean(false),
                node.path("unreadCount").asInt(0),
                score(node));
    }

    private List<DatedRead> onlyIndividualReads(List<Read> reads) {

        Map<Read, Long> sameSecond = reads.stream().collect(
                Collectors.groupingBy(read -> read, Collectors.counting()));

        return reads.stream()
                .filter(read -> read.second() > 0)
                .filter(read -> sameSecond.get(read) < BULK_SIZE)
                .map(read -> new DatedRead(read.mangaId(),
                        Instant.ofEpochSecond(read.second()).atZone(zone)))
                .toList();
    }

    private static Stats.Totals totals(
            int chapters, int dated,
            Map<Integer, Integer> readsByManga, Map<Integer, Manga> mangas) {

        int caughtUp = 0;
        int unfinished = 0;
        int notStarted = 0;

        for (Manga manga : mangas.values()) {
            if (!manga.inLibrary()) {
                continue;
            }
            if (!readsByManga.containsKey(manga.id())) {
                notStarted++;
            } else if (manga.unread() == 0) {
                caughtUp++;
            } else {
                unfinished++;
            }
        }

        return new Stats.Totals(chapters, chapters - dated,
                readsByManga.size(), caughtUp, unfinished, notStarted);
    }

    private Stats.Streak streak(List<DatedRead> reads) {

        NavigableSet<LocalDate> days = new TreeSet<>();
        reads.forEach(read -> days.add(read.at().toLocalDate()));

        int best = 0;
        int run = 0;
        LocalDate previous = null;

        for (LocalDate day : days) {
            run = previous != null && previous.plusDays(1).equals(day) ? run + 1 : 1;
            best = Math.max(best, run);
            previous = day;
        }

        // A sequência só se perde quando passa um dia inteiro sem ler
        boolean alive = previous != null
                && !previous.isBefore(LocalDate.now(zone).minusDays(1));

        return new Stats.Streak(alive ? run : 0, best, days.size());
    }

    private static List<Stats.Year> years(
            List<DatedRead> reads, Map<Integer, Manga> mangas) {

        Map<Integer, List<DatedRead>> byYear = new TreeMap<>(Comparator.reverseOrder());
        for (DatedRead read : reads) {
            byYear.computeIfAbsent(read.at().getYear(), year -> new ArrayList<>())
                    .add(read);
        }

        return byYear.entrySet().stream()
                .map(entry -> year(entry.getKey(), entry.getValue(), mangas))
                .toList();
    }

    private static Stats.Year year(
            int year, List<DatedRead> reads, Map<Integer, Manga> mangas) {

        Map<LocalDate, Integer> days = new TreeMap<>();
        Map<Integer, Integer> byManga = new HashMap<>();
        int[] months = new int[12];

        for (DatedRead read : reads) {
            days.merge(read.at().toLocalDate(), 1, Integer::sum);
            byManga.merge(read.mangaId(), 1, Integer::sum);
            months[read.at().getMonthValue() - 1]++;
        }

        int busiest = 0;
        for (int month = 1; month < 12; month++) {
            if (months[month] > months[busiest]) {
                busiest = month;
            }
        }

        List<Stats.TopManga> top = byManga.entrySet().stream()
                .filter(entry -> mangas.containsKey(entry.getKey()))
                .sorted(Map.Entry.<Integer, Integer>comparingByValue().reversed())
                .limit(5)
                .map(entry -> {
                    Manga manga = mangas.get(entry.getKey());
                    return new Stats.TopManga(manga.id(), manga.title(),
                            manga.coverUrl(), entry.getValue());
                })
                .toList();

        return new Stats.Year(year, reads.size(), byManga.size(), days.size(),
                busiest + 1, days, top,
                genres(byManga, mangas).stream().limit(3).toList());
    }

    private static int[] histogram(
            List<DatedRead> reads, int size,
            ToIntFunction<DatedRead> bucket) {

        int[] counts = new int[size];
        reads.forEach(read -> counts[bucket.applyAsInt(read)]++);
        return counts;
    }

    private static List<Stats.Count> genres(
            Map<Integer, Integer> readsByManga, Map<Integer, Manga> mangas) {

        Map<String, Integer> counts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        readsByManga.forEach((id, count) -> {
            if (mangas.containsKey(id)) {
                mangas.get(id).genres().forEach(
                        genre -> counts.merge(genre, count, Integer::sum));
            }
        });
        return largest(counts);
    }

    private static List<Stats.Count> sources(
            Map<Integer, Integer> readsByManga, Map<Integer, Manga> mangas) {

        Map<String, Integer> counts = new TreeMap<>();
        readsByManga.forEach((id, count) -> {
            Manga manga = mangas.get(id);
            if (manga != null && manga.source() != null) {
                counts.merge(manga.source(), count, Integer::sum);
            }
        });
        return largest(counts);
    }

    private static List<Stats.Count> largest(Map<String, Integer> counts) {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(MAX_BARS)
                .map(entry -> new Stats.Count(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static Stats.Scores scores(Map<Integer, Manga> mangas) {

        List<Manga> scored = mangas.values().stream()
                .filter(manga -> manga.score() != null)
                .toList();

        int[] distribution = new int[10];
        Map<String, List<Integer>> byGenre = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        for (Manga manga : scored) {
            distribution[manga.score() - 1]++;
            manga.genres().forEach(genre -> byGenre
                    .computeIfAbsent(genre, name -> new ArrayList<>())
                    .add(manga.score()));
        }

        // Um só manga não chega para dizer que se gosta de um género
        List<Stats.GenreScore> genres = byGenre.entrySet().stream()
                .filter(entry -> entry.getValue().size() >= MIN_SCORED_PER_GENRE)
                .map(entry -> new Stats.GenreScore(entry.getKey(),
                        average(entry.getValue()), entry.getValue().size()))
                .sorted(Comparator.comparingDouble(Stats.GenreScore::average).reversed())
                .limit(5)
                .toList();

        return new Stats.Scores(scored.size(),
                average(scored.stream().map(Manga::score).toList()),
                distribution, genres);
    }

    private static double average(List<Integer> values) {
        return values.stream().mapToInt(Integer::intValue).average().orElse(0);
    }

    private static List<Stats.Forgotten> forgotten(
            List<Read> reads, Map<Integer, Manga> mangas) {

        Map<Integer, Long> lastRead = new HashMap<>();
        reads.forEach(read -> lastRead.merge(
                read.mangaId(), read.second(), Math::max));

        long limit = Instant.now().minus(FORGOTTEN_AFTER).getEpochSecond();

        return mangas.values().stream()
                .filter(manga -> manga.inLibrary() && manga.unread() > 0)
                .filter(manga -> lastRead.getOrDefault(manga.id(), 0L) > 0)
                .filter(manga -> lastRead.get(manga.id()) < limit)
                .sorted(Comparator.comparingLong(manga -> lastRead.get(manga.id())))
                .limit(MAX_FORGOTTEN)
                .map(manga -> new Stats.Forgotten(manga.id(), manga.title(),
                        manga.coverUrl(), manga.unread(),
                        Instant.ofEpochSecond(lastRead.get(manga.id()))))
                .toList();
    }

    private Stats.Reading reading(List<ReadingLog.Entry> log) {

        TreeMap<LocalDate, Long> byDay = new TreeMap<>();
        long seconds = 0;
        long pages = 0;
        int rereads = 0;

        for (ReadingLog.Entry entry : log) {
            if (entry.isFinish()) {
                continue;
            }
            byDay.merge(entry.at().atZone(zone).toLocalDate(),
                    (long) entry.seconds(), Long::sum);
            seconds += entry.seconds();
            pages += entry.pages();
            rereads += entry.reread() ? 1 : 0;
        }

        return new Stats.Reading(byDay.isEmpty() ? null : byDay.firstKey(),
                seconds, pages, rereads, byDay);
    }
}
