package mangahub_backend.Controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import mangahub_backend.Dto.HistoryPage;
import mangahub_backend.Dto.LibraryManga;
import mangahub_backend.Dto.Source;
import mangahub_backend.Service.MangaService;

@RestController
@RequestMapping("/api")
public class LibraryController {

    private final MangaService mangaService;

    public LibraryController(MangaService mangaService) {
        this.mangaService = mangaService;
    }

    @GetMapping("/sources")
    public List<Source> getSources() {
        return mangaService.getSources();
    }

    @GetMapping("/library")
    public List<LibraryManga> getLibrary() {
        return mangaService.getLibrary();
    }

    @GetMapping("/history")
    public HistoryPage getHistory(@RequestParam(defaultValue = "1") int page) {
        return mangaService.getHistory(page);
    }
}
