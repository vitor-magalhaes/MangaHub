package mangahub_backend.Controller;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import mangahub_backend.Dto.ProgressRequest;
import mangahub_backend.Dto.ReadRequest;
import mangahub_backend.Dto.ReaderChapter;
import mangahub_backend.Dto.ReadingRequest;
import mangahub_backend.Service.ChapterService;
import mangahub_backend.Service.ReadingLog;

@RestController
@RequestMapping("/api")
public class ChapterController {

    private final ChapterService chapterService;
    private final ReadingLog readingLog;

    public ChapterController(
            ChapterService chapterService, ReadingLog readingLog) {

        this.chapterService = chapterService;
        this.readingLog = readingLog;
    }

    @GetMapping("/chapters/{id}")
    public ReaderChapter openChapter(@PathVariable int id) {
        return chapterService.openChapter(id);
    }

    // Marcados à mão, sem os abrir
    @PutMapping("/chapters/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setRead(@Valid @RequestBody ReadRequest request) {
        chapterService.setRead(request.chapterIds(), request.read());
    }

    @PutMapping("/chapters/{id}/progress")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveProgress(
            @PathVariable int id,
            @Valid @RequestBody ProgressRequest progress) {

        boolean saved = chapterService.saveProgress(id, progress);

        // O Suwayomi só sabe a hora a que recebe o progresso; a hora a que o
        // capítulo foi mesmo lido fica connosco
        if (saved && progress.read() && progress.at() != null) {
            readingLog.add(new ReadingLog.Entry(
                    pastOrNow(progress.at()), 0, id, 0, 0, false, true));
        }
    }

    // O relógio do telemóvel pode estar adiantado
    private static Instant pastOrNow(Instant at) {
        Instant now = Instant.now();
        return at == null || at.isAfter(now) ? now : at;
    }

    @PostMapping("/chapters/{id}/reading")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logReading(
            @PathVariable int id,
            @Valid @RequestBody ReadingRequest reading) {

        readingLog.addOnce(new ReadingLog.Entry(
                pastOrNow(reading.at()), reading.mangaId(), id,
                reading.seconds(), reading.pages(), reading.reread(), false));
    }

    @GetMapping("/manga/{mangaId}/chapters/{order}/pages/{page}")
    public ResponseEntity<byte[]> getPage(
            @PathVariable int mangaId,
            @PathVariable int order,
            @PathVariable int page) {

        return chapterService.getPage(mangaId, order, page);
    }
}
