package mangahub_backend.Dto;

// local indica que o pedido vem do próprio computador
public record AccessStatus(boolean local, boolean enabled, boolean allowed) {
}
