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

    @PutMapping("/chapters/{id}/progress")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveProgress(
            @PathVariable int id,
            @Valid @RequestBody ProgressRequest progress) {

        chapterService.saveProgress(id, progress);
    }

    @PostMapping("/chapters/{id}/reading")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logReading(
            @PathVariable int id,
            @Valid @RequestBody ReadingRequest reading) {

        readingLog.add(new ReadingLog.Entry(
                Instant.now(), reading.mangaId(), id,
                reading.seconds(), reading.pages(), reading.reread()));
    }

    @GetMapping("/manga/{mangaId}/chapters/{order}/pages/{page}")
    public ResponseEntity<byte[]> getPage(
            @PathVariable int mangaId,
            @PathVariable int order,
            @PathVariable int page) {

        return chapterService.getPage(mangaId, order, page);
    }
}
