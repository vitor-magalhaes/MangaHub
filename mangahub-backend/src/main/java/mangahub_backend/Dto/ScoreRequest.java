package mangahub_backend.Dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// score a null remove a classificação
public record ScoreRequest(@Min(1) @Max(10) Integer score) {
}
