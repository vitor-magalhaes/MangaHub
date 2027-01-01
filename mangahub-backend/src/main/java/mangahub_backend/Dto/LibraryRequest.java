package mangahub_backend.Dto;

import jakarta.validation.constraints.NotNull;

public record LibraryRequest(@NotNull Boolean inLibrary) {
}
