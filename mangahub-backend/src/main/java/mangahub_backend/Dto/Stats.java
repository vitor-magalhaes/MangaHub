package mangahub_backend.Dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record Stats(
        Totals totals,
        Streak streak,
        List<Year> years,
        int[] hours,
        int[] weekdays,
        List<Count> genres,
        List<Count> sources,
        Scores scores,
        List<Forgotten> forgotten,
        Reading reading) {

    // withoutDate: capítulos marcados em bloco ou sem data, fora da atividade
    public record Totals(
            int chapters,
            int withoutDate,
            int started,
            int caughtUp,
            int unfinished,
            int notStarted) {
    }

    public record Streak(int current, int best, int activeDays) {
    }

    public record Year(
            int year,
            int chapters,
            int mangas,
            int activeDays,
            int busiestMonth,
            Map<LocalDate, Integer> days,
            List<TopManga> topMangas,
            List<Count> topGenres) {
    }

    public record TopManga(int id, String title, String coverUrl, int chapters) {
    }

    public record Count(String name, int count) {
    }

    // distribution[0] corresponde ao score 1
    public record Scores(
            int count,
            double average,
            int[] distribution,
            List<GenreScore> genres) {
    }

    public record GenreScore(String name, double average, int count) {
    }

    public record Forgotten(
            int id,
            String title,
            String coverUrl,
            int unreadCount,
            Instant lastReadAt) {
    }

    // since é null enquanto não houver leituras registadas
    public record Reading(
            LocalDate since,
            long seconds,
            long pages,
            int rereads,
            Map<LocalDate, Long> secondsByDay) {
    }
}
