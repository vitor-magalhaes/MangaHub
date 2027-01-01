package mangahub_backend.Dto;

import java.util.List;

public record HistoryPage(
        List<HistoryEntry> entries,
        boolean hasNextPage) {
}
