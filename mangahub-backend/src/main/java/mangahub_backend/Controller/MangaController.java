package mangahub_backend.Controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import mangahub_backend.Dto.Chapter;
import mangahub_backend.Dto.LibraryRequest;
import mangahub_backend.Dto.MangaDetails;
import mangahub_backend.Dto.MangaSearchResult;
import mangahub_backend.Dto.ScoreRequest;
import mangahub_backend.Service.MangaService;

@RestController
@RequestMapping("/api/manga")
public class MangaController {

    private final MangaService mangaService;

    public MangaController(MangaService mangaService) {
        this.mangaService = mangaService;
    }

    @GetMapping("/search")
    public MangaSearchResult search(
            @RequestParam String sourceId,
            @RequestParam String query,
            @RequestParam(defaultValue = "1") int page) {

        return mangaService.search(sourceId, query, page);
    }

    @GetMapping("/{id}")
    public MangaDetails getDetails(@PathVariable int id) {
        return mangaService.getMangaDetails(id);
    }

    // Força a atualização dos detalhes através da extensão
    @PostMapping("/{id}/fetch")
    public MangaDetails fetchDetails(@PathVariable int id) {
        return mangaService.fetchMangaDetails(id);
    }

    @PutMapping("/{id}/score")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setScore(
            @PathVariable int id,
            @Valid @RequestBody ScoreRequest request) {

        mangaService.setScore(id, request.score());
    }

    @PutMapping("/{id}/library")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setInLibrary(
            @PathVariable int id,
            @Valid @RequestBody LibraryRequest request) {

        mangaService.setInLibrary(id, request.inLibrary());
    }

    @GetMapping("/{id}/chapters")
    public List<Chapter> getChapters(@PathVariable int id) {
        return mangaService.getMangaChapters(id);
    }

    @GetMapping("/{id}/cover")
    public ResponseEntity<byte[]> getCover(@PathVariable int id) {
        return mangaService.getCover(id);
    }
}
