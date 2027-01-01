package mangahub_backend.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
            boolean reread,
            Boolean finished) {

        // Marca apenas quando o capítulo acabou, sem tempo de leitura
        @JsonIgnore
        public boolean isFinish() {
            return Boolean.TRUE.equals(finished);
        }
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

    // O telemóvel repete o envio quando a ligação cai antes da resposta
    public synchronized void addOnce(Entry entry) {
        if (!getAll().contains(entry)) {
            add(entry);
        }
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

    // Junta registos de uma cópia de segurança sem repetir os que já existem
    public synchronized void merge(List<Entry> entries) {
        Set<Entry> existing = new HashSet<>(getAll());
        for (Entry entry : entries) {
            if (existing.add(entry)) {
                add(entry);
            }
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
