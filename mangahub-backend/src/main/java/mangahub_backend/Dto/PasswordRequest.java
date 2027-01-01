package mangahub_backend.Dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PasswordRequest(@NotNull @Size(min = 6, max = 100) String password) {
}
