package mangahub_backend.Controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

// Usa um servidor HTTP local a fazer de Suwayomi
@SpringBootTest
@AutoConfigureMockMvc
class MangaControllerTests {

    private static final byte[] COVER = {1, 2, 3};

    private static HttpServer suwayomi;
    private static volatile boolean fetched;
    private static volatile String forcedResponse;
    private static volatile String lastMutation;

    @Autowired
    private MockMvc mvc;

    @DynamicPropertySource
    static void startSuwayomi(DynamicPropertyRegistry registry) throws IOException {
        suwayomi = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);

        suwayomi.createContext("/api/graphql", exchange -> {
            String request = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            reply(exchange, 200, "application/json",
                    answer(request).getBytes(StandardCharsets.UTF_8));
        });
        suwayomi.createContext("/api/v1/manga/7/thumbnail",
                exchange -> reply(exchange, 200, "image/webp", COVER));

        suwayomi.start();
        registry.add("suwayomi.base-url",
                () -> "http://127.0.0.1:" + suwayomi.getAddress().getPort());
    }

    @AfterAll
    static void stopSuwayomi() {
        suwayomi.stop(0);
    }

    @BeforeEach
    void reset() {
        fetched = false;
        forcedResponse = null;
        lastMutation = null;
    }

    private static String answer(String request) {
        if (forcedResponse != null) {
            return forcedResponse;
        }
        if (request.contains("fetchMangaAndChapters")) {
            fetched = true;
            return "{\"data\":{\"fetchMangaAndChapters\":{\"clientMutationId\":null}}}";
        }
        if (request.contains("FetchChapterPages")) {
            fetched = true;
            return """
                {"data":{"fetchChapterPages":{"pages":["/a","/b"],"chapter":{"name":"Ch. 1","mangaId":7,
                  "sourceOrder":1,"lastPageRead":1,"isRead":false,"manga":{"title":"Berserk"}}}}}
                """;
        }
        if (request.contains("GetChapterProgress")) {
            return "{\"data\":{\"chapter\":{\"isRead\":false,\"lastPageRead\":5}}}";
        }
        if (request.contains("GetRecentChapters")) {
            return """
                {"data":{"chapters":{"nodes":[
                  {"id":5,"name":"Ch. 5","isRead":false,"fetchedAt":"1700000300",
                   "manga":{"id":1,"title":"A","thumbnailUrl":"/x","inLibraryAt":"1700000000"}},
                  {"id":9,"name":"Ch. 9","isRead":true,"fetchedAt":"1700000200",
                   "manga":{"id":2,"title":"B","thumbnailUrl":null,"inLibraryAt":"1700000000"}},
                  {"id":4,"name":"Ch. 4","isRead":true,"fetchedAt":"1700000100",
                   "manga":{"id":1,"title":"A","thumbnailUrl":"/x","inLibraryAt":"1700000000"}},
                  {"id":3,"name":"Antigo","isRead":true,"fetchedAt":"1600000000",
                   "manga":{"id":1,"title":"A","thumbnailUrl":"/x","inLibraryAt":"1700000000"}}]}}}
                """;
        }
        if (request.contains("mutation")
                && !request.contains("fetchMangaAndChapters")
                && !request.contains("fetchSourceManga")) {
            lastMutation = request;
            return "{\"data\":{}}";
        }
        if (request.contains("GetSources")) {
            return """
                {"data":{"sources":{"nodes":[
                  {"id":"0","name":"Local source","lang":"localsourcelang"},
                  {"id":"6084907896154116083","name":"MangaFire","lang":"en"},
                  {"id":"6228021941803932286","name":"MangaFire","lang":"fr"},
                  {"id":"6247824327199706550","name":"Asura Scans","lang":"en"}]}}}
                """;
        }
        if (request.contains("GetLibrary")) {
            return """
                {"data":{"mangas":{"nodes":[
                  {"id":2,"title":"Zeta","thumbnailUrl":null,"unreadCount":0,"source":null},
                  {"id":1,"title":"alfa","thumbnailUrl":"/x","unreadCount":3,
                   "source":{"displayName":"Asura Scans (EN)"}}]}}}
                """;
        }
        if (request.contains("GetHistory")) {
            // A segunda página tem de pedir os capítulos a partir do 50
            return request.contains("\"offset\":50") ? """
                {"data":{"chapters":{"pageInfo":{"hasNextPage":false},"nodes":[
                  {"id":70,"name":"Ch. 1","lastReadAt":"1700000000",
                   "manga":{"id":7,"title":"Berserk","thumbnailUrl":"/x"}}]}}}
                """ : "{\"data\":{\"chapters\":{\"pageInfo\":{\"hasNextPage\":true},\"nodes\":[]}}}";
        }
        if (request.contains("fetchSourceManga")) {
            return """
                {"data":{"fetchSourceManga":{"hasNextPage":true,"mangas":[
                  {"id":7,"title":"Berserk","thumbnailUrl":"/api/v1/manga/7/thumbnail","inLibrary":false},
                  {"id":8,"title":"Sem capa","thumbnailUrl":null,"inLibrary":true}]}}}
                """;
        }
        if (request.contains("GetMangaChapters")) {
            return fetched ? """
                {"data":{"manga":{"id":7,"chapters":{"totalCount":2,"nodes":[
                  {"id":70,"name":"Ch. 1","chapterNumber":1.0,"sourceOrder":1,"scanlator":null,
                   "uploadDate":"0","isRead":true,"isDownloaded":false,"lastPageRead":4},
                  {"id":71,"name":"Ch. 1.5","chapterNumber":1.5,"sourceOrder":2,"scanlator":"Grupo",
                   "uploadDate":"1700000000000","isRead":false,"isDownloaded":false,"lastPageRead":0}]}}}}
                """ : "{\"data\":{\"manga\":{\"id\":7,\"chapters\":{\"totalCount\":0,\"nodes\":[]}}}}";
        }
        return """
            {"data":{"manga":{"id":7,"title":"Berserk","author":"Kentaro Miura","artist":null,
              "description":%s,"genre":["Action"],"status":"ONGOING",
              "thumbnailUrl":"/api/v1/manga/7/thumbnail","initialized":%s,"inLibrary":false,
              "meta":[{"key":"outra","value":"x"},{"key":"mangahub_score","value":"8"}]}}}
            """.formatted(fetched ? "\"Guts\"" : "null", fetched);
    }

    private static void reply(HttpExchange exchange, int status, String type, byte[] body)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    @Test
    void searchReturnsOurFormatWithBackendCovers() throws Exception {
        mvc.perform(get("/api/manga/search").param("sourceId", "1").param("query", "b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasNextPage").value(true))
                .andExpect(jsonPath("$.mangas[0].coverUrl").value("/api/manga/7/cover"))
                .andExpect(jsonPath("$.mangas[1].coverUrl").isEmpty());
    }

    @Test
    void sourcesAreSortedWithoutLocalAndHiddenLanguages() throws Exception {
        mvc.perform(get("/api/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Asura Scans"))
                .andExpect(jsonPath("$[1].id").value("6084907896154116083"));
    }

    @Test
    void libraryIsSortedByTitle() throws Exception {
        mvc.perform(get("/api/library"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("alfa"))
                .andExpect(jsonPath("$[0].coverUrl").value("/api/manga/1/cover"))
                .andExpect(jsonPath("$[0].unreadCount").value(3))
                .andExpect(jsonPath("$[1].sourceName").isEmpty());
    }

    @Test
    void historyIsPaged() throws Exception {
        mvc.perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasNextPage").value(true));
        mvc.perform(get("/api/history").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasNextPage").value(false))
                .andExpect(jsonPath("$.entries[0].mangaId").value(7))
                .andExpect(jsonPath("$.entries[0].readAt").value("2023-11-14T22:13:20Z"));
    }

    @Test
    void detailsAreFetchedOnFirstVisit() throws Exception {
        mvc.perform(get("/api/manga/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Guts"))
                .andExpect(jsonPath("$.score").value(8))
                .andExpect(jsonPath("$.artist").isEmpty())
                .andExpect(jsonPath("$.genres[0]").value("Action"))
                .andExpect(jsonPath("$.coverUrl").value("/api/manga/7/cover"));
    }

    @Test
    void chaptersAreFetchedAndSortedNewestFirst() throws Exception {
        mvc.perform(get("/api/manga/7/chapters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].number").value(1.5))
                .andExpect(jsonPath("$[0].uploadedAt").value("2023-11-14T22:13:20Z"))
                .andExpect(jsonPath("$[1].uploadedAt").isEmpty())
                .andExpect(jsonPath("$[1].read").value(true));
    }

    @Test
    void coverIsProxied() throws Exception {
        mvc.perform(get("/api/manga/7/cover"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/webp"))
                .andExpect(content().bytes(COVER));
    }

    @Test
    void missingCoverIsNotFoundEvenWhenOnlyImagesAreAccepted() throws Exception {
        mvc.perform(get("/api/manga/99/cover").accept(MediaType.IMAGE_PNG))
                .andExpect(status().isNotFound());
    }

    @Test
    void missingMangaIsNotFound() throws Exception {
        forcedResponse = """
            {"errors":[{"message":"The field at path '/manga' was declared as a non null type, but...",
              "path":["manga"]}]}
            """;
        mvc.perform(get("/api/manga/99")).andExpect(status().isNotFound());
    }

    @Test
    void graphQlErrorsBecomeBadGateway() throws Exception {
        forcedResponse = """
            {"data":{"fetchMangaAndChapters":null},"errors":[{"message":
              "Exception while fetching data (/fetchMangaAndChapters) : Falhou\\r\\n\\tat Foo.bar"}]}
            """;
        mvc.perform(get("/api/manga/7/chapters"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("Falhou"));
    }

    @Test
    void chapterOpensWithPagesAndNeighbours() throws Exception {
        mvc.perform(get("/api/chapters/70"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mangaTitle").value("Berserk"))
                .andExpect(jsonPath("$.pages.length()").value(2))
                .andExpect(jsonPath("$.pages[1]").value("/api/manga/7/chapters/1/pages/1"))
                .andExpect(jsonPath("$.lastPageRead").value(1))
                .andExpect(jsonPath("$.previousChapterId").isEmpty())
                .andExpect(jsonPath("$.nextChapterId").value(71));
    }

    @Test
    void progressNeverMarksAChapterAsUnread() throws Exception {
        mvc.perform(put("/api/chapters/70/progress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"page\":3,\"read\":false}"))
                .andExpect(status().isNoContent());

        assertTrue(lastMutation.contains("\"lastPageRead\":3"));
        assertFalse(lastMutation.contains("isRead"));
    }

    @Test
    void progressMadeOfflineNeverGoesBackwards() throws Exception {
        mvc.perform(put("/api/chapters/70/progress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"page":3,"read":false,"at":"2026-12-31T20:00:00Z"}"""))
                .andExpect(status().isNoContent());
        assertNull(lastMutation);

        mvc.perform(put("/api/chapters/70/progress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"page":9,"read":true,"at":"2026-12-31T20:00:00Z"}"""))
                .andExpect(status().isNoContent());
        assertTrue(lastMutation.contains("\"isRead\":true"));
    }

    @Test
    void mangaIsAddedToTheLibrary() throws Exception {
        mvc.perform(put("/api/manga/7/library")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inLibrary\":true}"))
                .andExpect(status().isNoContent());
        assertTrue(lastMutation.contains("\"inLibrary\":true"));

        mvc.perform(put("/api/manga/7/library")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void chaptersAreMarkedByHand() throws Exception {
        mvc.perform(put("/api/chapters/read")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chapterIds\":[70,71],\"read\":false}"))
                .andExpect(status().isNoContent());
        assertTrue(lastMutation.contains("[70,71]"));
        assertTrue(lastMutation.contains("\"isRead\":false"));
        assertTrue(lastMutation.contains("\"lastPageRead\":0"));
    }

    @Test
    void scoreIsSavedRemovedAndValidated() throws Exception {
        mvc.perform(score("9")).andExpect(status().isNoContent());
        assertTrue(lastMutation.contains("\"value\":\"9\""));

        mvc.perform(score("null")).andExpect(status().isNoContent());
        assertTrue(lastMutation.contains("deleteMangaMeta"));

        lastMutation = null;
        mvc.perform(score("11")).andExpect(status().isBadRequest());
        assertNull(lastMutation);
    }

    private static MockHttpServletRequestBuilder score(String value) {
        return put("/api/manga/7/score")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"score\":" + value + "}");
    }

    @Test
    void updatesAreGroupedByMangaWithoutInitialChapters() throws Exception {
        mvc.perform(get("/api/updates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("A"))
                .andExpect(jsonPath("$[0].chapters.length()").value(2))
                .andExpect(jsonPath("$[0].updatedAt").value("2023-11-14T22:18:20Z"))
                .andExpect(jsonPath("$[1].chapters[0].read").value(true));
    }

    @Test
    void statusIsReadyWhenSuwayomiAnswers() throws Exception {
        mvc.perform(get("/api/suwayomi/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("READY"));
    }
}
