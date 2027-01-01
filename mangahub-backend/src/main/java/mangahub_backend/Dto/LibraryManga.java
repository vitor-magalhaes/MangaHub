package mangahub_backend.Dto;

public record LibraryManga(
        int id,
        String title,
        String coverUrl,
        String sourceName,
        int unreadCount) {
}
