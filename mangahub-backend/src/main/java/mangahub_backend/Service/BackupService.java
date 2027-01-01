package mangahub_backend.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Dto.Backup;
import mangahub_backend.Dto.BackupList;
import mangahub_backend.Exception.BackupException;
import mangahub_backend.Process.SuwayomiProcess;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// Cada cópia é um zip com a biblioteca do Suwayomi (mangas, capítulos lidos,
// scores) e o registo de leitura, que só o MangaHub tem.
// A palavra-passe e as sessões do telemóvel ficam de fora.
@Service
public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);

    private static final String LIBRARY = "biblioteca.tachibk";
    private static final String READING = "leituras.json";
    private static final String CHAPTERS = "capitulos.json";

    private static final Pattern NAME =
            Pattern.compile("mangahub-\\d{4}-\\d{2}-\\d{2}-\\d{6}\\.zip");
    private static final DateTimeFormatter NAME_FORMAT =
            DateTimeFormatter.ofPattern("'mangahub-'yyyy-MM-dd-HHmmss'.zip'");

    private static final int KEEP = 14;
    private static final Duration EVERY = Duration.ofDays(1);
    private static final Duration RESTORE_TIMEOUT = Duration.ofMinutes(10);
    private static final int MAX_ENTRY_BYTES = 500 * 1024 * 1024;

    // Os identificadores mudam numa instalação nova; os endereços não
    public record ChapterIdentity(
            int chapterId, String url, String sourceId, String mangaUrl) {

        String key() {
            return sourceId + "\n" + mangaUrl + "\n" + url;
        }
    }

    private final SuwayomiClient client;
    private final SuwayomiProcess suwayomi;
    private final ReadingLog readingLog;
    private final ObjectMapper objectMapper;
    private final Path folder;
    private final boolean automatic;

    public BackupService(
            SuwayomiClient client,
            SuwayomiProcess suwayomi,
            ReadingLog readingLog,
            ObjectMapper objectMapper,
            @Value("${mangahub.backup-dir}") String folder,
            @Value("${mangahub.auto-backup}") boolean automatic) {

        this.client = client;
        this.suwayomi = suwayomi;
        this.readingLog = readingLog;
        this.objectMapper = objectMapper;
        this.folder = Path.of(folder).toAbsolutePath().normalize();
        this.automatic = automatic;
    }

    // Uma por dia, enquanto o MangaHub estiver a ser usado
    @Scheduled(initialDelay = 60_000, fixedDelay = 30 * 60_000)
    public void createDaily() {
        if (!automatic || suwayomi.getState() != SuwayomiProcess.State.READY) {
            return;
        }
        try {
            List<Backup> backups = list().backups();
            if (backups.isEmpty() || backups.getFirst().at()
                    .isBefore(Instant.now().minus(EVERY))) {
                create();
            }
        } catch (RuntimeException e) {
            log.error("A cópia de segurança automática falhou", e);
        }
    }

    public BackupList list() {
        if (!Files.isDirectory(folder)) {
            return new BackupList(folder.toString(), List.of());
        }
        try (Stream<Path> files = Files.list(folder)) {
            List<Backup> backups = files
                    .filter(file -> NAME.matcher(file.getFileName().toString()).matches())
                    .map(BackupService::toBackup)
                    .sorted(Comparator.comparing(Backup::name).reversed())
                    .toList();
            return new BackupList(folder.toString(), backups);
        } catch (IOException e) {
            throw new BackupException("Não foi possível ler a pasta das cópias.", e);
        }
    }

    public synchronized Backup create() {
        try {
            byte[] library = client.createBackup();
            if (library == null || library.length == 0) {
                throw new BackupException("O Suwayomi devolveu uma cópia vazia.");
            }
            List<ReadingLog.Entry> entries = readingLog.getAll();

            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
                write(zip, LIBRARY, library);
                write(zip, READING, objectMapper.writeValueAsBytes(entries));
                write(zip, CHAPTERS, objectMapper.writeValueAsBytes(identify(entries)));
            }

            // Escreve ao lado e troca, para nunca ficar uma cópia a meio
            Files.createDirectories(folder);
            Path file = folder.resolve(LocalDateTime.now().format(NAME_FORMAT));
            Path temporary = folder.resolve(file.getFileName() + ".tmp");
            Files.write(temporary, bytes.toByteArray());
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);

            deleteOld();
            return toBackup(file);
        } catch (IOException e) {
            throw new BackupException("Não foi possível guardar a cópia em " + folder, e);
        }
    }

    public Path getFile(String name) {
        Path file = folder.resolve(name);
        if (!NAME.matcher(name).matches() || !Files.isRegularFile(file)) {
            throw new BackupException("Essa cópia já não existe.");
        }
        return file;
    }

    public void restore(String name) {
        try {
            restore(Files.readAllBytes(getFile(name)));
        } catch (IOException e) {
            throw new BackupException("Não foi possível ler a cópia.", e);
        }
    }

    // Junta a cópia ao que já existe; não apaga nada
    public synchronized void restore(byte[] content) {

        Map<String, byte[]> files = unzip(content);
        if (!files.containsKey(LIBRARY) || !files.containsKey(READING)
                || !files.containsKey(CHAPTERS)) {
            throw new BackupException("Esse ficheiro não é uma cópia do MangaHub.");
        }
        ReadingLog.Entry[] entries =
                objectMapper.readValue(files.get(READING), ReadingLog.Entry[].class);
        ChapterIdentity[] identities =
                objectMapper.readValue(files.get(CHAPTERS), ChapterIdentity[].class);

        // Para se poder voltar atrás
        create();

        waitForRestore(client.restoreBackup(files.get(LIBRARY)));
        readingLog.merge(translate(List.of(entries), List.of(identities)));
    }

    private void waitForRestore(String id) {
        Instant deadline = Instant.now().plus(RESTORE_TIMEOUT);
        while (Instant.now().isBefore(deadline)) {
            switch (client.getRestoreState(id)) {
                case "SUCCESS" -> {
                    return;
                }
                case "FAILURE" -> throw new BackupException(
                        "O Suwayomi não conseguiu repor a cópia.");
                default -> {
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new BackupException("A reposição foi interrompida.", e);
                    }
                }
            }
        }
        throw new BackupException("A reposição está a demorar demasiado.");
    }

    private List<ChapterIdentity> identify(List<ReadingLog.Entry> entries) {
        List<Integer> ids = entries.stream()
                .map(ReadingLog.Entry::chapterId).distinct().toList();

        return ids.isEmpty() ? List.of() : client.getChapterIdentities(ids).valueStream()
                .map(BackupService::toIdentity).toList();
    }

    // Troca os identificadores antigos pelos que os capítulos têm agora.
    // O que já não existe na biblioteca não tem a que se ligar.
    private List<ReadingLog.Entry> translate(
            List<ReadingLog.Entry> entries, List<ChapterIdentity> identities) {

        if (identities.isEmpty()) {
            return List.of();
        }

        Map<Integer, String> oldKeys = new HashMap<>();
        identities.forEach(chapter -> oldKeys.put(chapter.chapterId(), chapter.key()));

        Map<String, JsonNode> current = new HashMap<>();
        client.findChaptersByUrl(identities.stream()
                        .map(ChapterIdentity::url).distinct().toList())
                .forEach(node -> current.put(toIdentity(node).key(), node));

        List<ReadingLog.Entry> translated = new ArrayList<>();
        for (ReadingLog.Entry entry : entries) {
            JsonNode chapter = current.get(oldKeys.get(entry.chapterId()));
            if (chapter != null) {
                translated.add(new ReadingLog.Entry(
                        entry.at(),
                        entry.mangaId() == 0 ? 0
                                : chapter.path("manga").path("id").asInt(),
                        chapter.path("id").asInt(),
                        entry.seconds(), entry.pages(),
                        entry.reread(), entry.finished()));
            }
        }
        return translated;
    }

    private static ChapterIdentity toIdentity(JsonNode chapter) {
        return new ChapterIdentity(
                chapter.path("id").asInt(),
                chapter.path("url").asString(""),
                chapter.path("manga").path("sourceId").asString(""),
                chapter.path("manga").path("url").asString(""));
    }

    private void deleteOld() throws IOException {
        for (Backup old : list().backups().stream().skip(KEEP).toList()) {
            Files.deleteIfExists(folder.resolve(old.name()));
        }
    }

    private static void write(ZipOutputStream zip, String name, byte[] content)
            throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    private static Map<String, byte[]> unzip(byte[] content) {
        Map<String, byte[]> files = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(
                new ByteArrayInputStream(content), StandardCharsets.UTF_8)) {

            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (Arrays.asList(LIBRARY, READING, CHAPTERS).contains(entry.getName())) {
                    files.put(entry.getName(), zip.readNBytes(MAX_ENTRY_BYTES));
                }
            }
            return files;
        } catch (IOException e) {
            throw new BackupException("O ficheiro está danificado.", e);
        }
    }

    private static Backup toBackup(Path file) {
        try {
            return new Backup(file.getFileName().toString(),
                    Files.getLastModifiedTime(file).toInstant(), Files.size(file));
        } catch (IOException e) {
            throw new BackupException("Não foi possível ler a cópia.", e);
        }
    }
}
