package mangahub_backend.Dto;

// url é null quando o computador não está ligado a uma rede
public record PhoneStatus(boolean enabled, String url) {
}
