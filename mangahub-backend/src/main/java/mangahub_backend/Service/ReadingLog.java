package mangahub_backend.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

// Regista o tempo de leitura, que o Suwayomi não guarda.
// Cada linha do ficheiro é um registo, por isso só se acrescenta ao fim.
@Component
public class ReadingLog {

    public record Entry(
            Instant at,
            int mangaId,
            int chapterId,
            int seconds,
            int pages,
            boolean reread) {
    }

    private static final Logger log = LoggerFactory.getLogger(ReadingLog.class);

    private final Path file;
    private final ObjectMapper objectMapper;

    public ReadingLog(
            @Value("${mangahub.data-dir}") String dataDir,
            ObjectMapper objectMapper) {

        this.file = Path.of(dataDir, "leituras.jsonl");
        this.objectMapper = objectMapper;
    }

    public synchronized void add(Entry entry) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file,
                    objectMapper.writeValueAsString(entry) + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao guardar a leitura", e);
        }
    }

    public synchronized List<Entry> getAll() {

        if (!Files.exists(file)) {
            return List.of();
        }

        List<Entry> entries = new ArrayList<>();

        try {
            for (String line : Files.readAllLines(file)) {
                try {
                    entries.add(objectMapper.readValue(line, Entry.class));
                } catch (JacksonException e) {
                    // Uma linha incompleta não pode estragar as estatísticas
                    log.warn("Registo de leitura ignorado: {}", line);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao ler as leituras", e);
        }

        return entries;
    }
}
