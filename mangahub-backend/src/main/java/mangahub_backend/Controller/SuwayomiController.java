package mangahub_backend.Controller;

import mangahub_backend.Client.SuwayomiClient;
import mangahub_backend.Service.MangaService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/suwayomi")
public class SuwayomiController {

    private final SuwayomiClient client;
    private final MangaService mangaService;

    public SuwayomiController(SuwayomiClient client, MangaService mangaService) {
        this.client = client;
        this.mangaService = mangaService;
    }

    @GetMapping("/status")
    public String status() {
        return client.testConnection();
    }

    @GetMapping("/search")
    public String searchManga(
            @RequestParam String sourceId,
            @RequestParam String query,
            @RequestParam(defaultValue = "1") int page) {

        return client.searchManga(sourceId, query, page);
    }

    @GetMapping ("/manga/{id}")
    public String getMangaDetails(@PathVariable int id){
        return mangaService.getMangaDetails(id);
    }

    @PostMapping ("/manga/{id}/fetch")
        public String fetchMangaDetails(@PathVariable int id){
            return client.fetchMangaDetails(id);
        }

   
@GetMapping("/manga/{id}/chapters")
public String getMangaChapters(@PathVariable int id) {
    return mangaService.getMangaChapters(id);
}

@GetMapping("/chapter/{id}")
public String getChapterDetails(@PathVariable int id) {
    return client.getChapterDetails(id);
}

@PostMapping("/chapter/{id}/fetch-pages")
public String fetchChapterPages(@PathVariable int id) {
    return client.fetchChapterPages(id);
}

@GetMapping("/manga/{mangaId}/chapter/{chapter}/page/{page}")
public ResponseEntity<byte[]> getChapterPage(
        @PathVariable int mangaId,
        @PathVariable int chapter,
        @PathVariable int page,
        @RequestParam String sourceId) {

    ResponseEntity<byte[]> response = client.getChapterPage(
            mangaId, chapter, page, sourceId
    );

    MediaType contentType = response.getHeaders().getContentType();

    return ResponseEntity.ok()
            .contentType(contentType != null
                    ? contentType
                    : MediaType.APPLICATION_OCTET_STREAM)
            .body(response.getBody());
}
 
}
