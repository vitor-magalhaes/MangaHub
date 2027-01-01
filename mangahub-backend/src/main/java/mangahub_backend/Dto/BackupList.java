package mangahub_backend.Dto;

import java.util.List;

// Da mais recente para a mais antiga
public record BackupList(String folder, List<Backup> backups) {
}
