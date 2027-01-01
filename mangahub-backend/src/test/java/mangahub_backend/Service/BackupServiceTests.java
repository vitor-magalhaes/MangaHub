package mangahub_backend.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Dto.Backup;
import mangahub_backend.Exception.BackupException;
import mangahub_backend.Process.SuwayomiProcess;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class BackupServiceTests {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final byte[] LIBRARY = {1, 2, 3};

    @TempDir
    Path dir;

    private final SuwayomiClient client = mock(SuwayomiClient.class);

    private ReadingLog log(String name) {
        return new ReadingLog(dir.resolve(name).toString(), JSON);
    }

    private BackupService service(ReadingLog log) {
        return new BackupService(client, mock(SuwayomiProcess.class), log, JSON,
                dir.resolve("copias").toString(), false);
    }

    private static JsonNode chapter(int id, int mangaId) {
        return JSON.valueToTree(List.of(Map.of("id", id, "url", "/c/1",
                "manga", Map.of("id", mangaId, "url", "/m/1", "sourceId", "99"))));
    }

    @Test
    void restoringInANewInstallationFollowsTheNewIdentifiers() {
        when(client.createBackup()).thenReturn(LIBRARY);
        when(client.getChapterIdentities(List.of(10))).thenReturn(chapter(10, 5));
        when(client.getChapterIdentities(List.of(70))).thenReturn(chapter(70, 7));
        when(client.findChaptersByUrl(List.of("/c/1"))).thenReturn(chapter(70, 7));
        when(client.restoreBackup(LIBRARY)).thenReturn("x");
        when(client.getRestoreState("x")).thenReturn("RESTORING_MANGA", "SUCCESS");

        Instant at = Instant.parse("2026-12-31T20:00:00Z");
        ReadingLog old = log("antigo");
        old.add(new ReadingLog.Entry(at, 5, 10, 60, 4, false, false));
        old.add(new ReadingLog.Entry(at, 0, 10, 0, 0, false, true));
        Backup backup = service(old).create();

        ReadingLog fresh = log("novo");
        service(fresh).restore(backup.name());
        // Repor duas vezes não repete os registos
        service(fresh).restore(backup.name());

        assertEquals(List.of(
                        new ReadingLog.Entry(at, 7, 70, 60, 4, false, false),
                        new ReadingLog.Entry(at, 0, 70, 0, 0, false, true)),
                fresh.getAll());
    }

    @Test
    void onlyTheNewestCopiesAreKept() throws Exception {
        when(client.createBackup()).thenReturn(LIBRARY);
        Path folder = Files.createDirectories(dir.resolve("copias"));
        for (int day = 10; day < 30; day++) {
            Files.write(folder.resolve("mangahub-2026-01-" + day + "-120000.zip"), LIBRARY);
        }
        Files.write(folder.resolve("outro.zip"), LIBRARY);

        BackupService service = service(log("x"));
        Backup newest = service.create();

        assertEquals(14, service.list().backups().size());
        assertEquals(newest, service.list().backups().getFirst());
        assertEquals(true, Files.exists(folder.resolve("outro.zip")));
    }

    @Test
    void foreignFilesAreRefusedBeforeTouchingTheLibrary() {
        BackupService service = service(log("x"));

        assertThrows(BackupException.class, () -> service.restore(new byte[] {5, 5}));
        assertThrows(BackupException.class, () -> service.getFile("../segredo.zip"));
        verify(client, never()).restoreBackup(any());
        verify(client, never()).findChaptersByUrl(anyList());
    }
}
