package mangahub_backend.Dto;

// O id é texto porque não cabe com exatidão num número de JavaScript
public record Source(
        String id,
        String name,
        String language) {
}
