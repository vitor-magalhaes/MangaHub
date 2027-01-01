package mangahub_backend.Dto;

public record MangaSummary(
        int id,
        String title,
        String coverUrl,
        boolean inLibrary) {
}
