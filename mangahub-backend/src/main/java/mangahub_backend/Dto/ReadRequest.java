package mangahub_backend.Dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record ReadRequest(@NotEmpty List<Integer> chapterIds, @NotNull Boolean read) {
}
