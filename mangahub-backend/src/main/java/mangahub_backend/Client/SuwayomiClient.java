
package mangahub_backend.Client;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class SuwayomiClient {

    private final RestClient restClient;

    // Construtor: configura a ligação ao Suwayomi
    public SuwayomiClient() {
        this.restClient = RestClient.builder()
                .baseUrl("http://127.0.0.1:4567")
                .build();
    }

    // 1. Testar a ligação ao Suwayomi
    public String testConnection() {

        Map<String, String> body = Map.of(
                "query", "{ __typename }"
        );

        return restClient.post()
                .uri("/api/graphql")
                .body(body)
                .retrieve()
                .body(String.class);
    }

    // 2. Pesquisar mangas numa extensão
    public String searchManga(String sourceId, String mangaName, int page) {

        String query = """
            mutation SearchManga(
                $source: LongString!,
                $name: String!,
                $page: Int!
            ) {
                fetchSourceManga(
                    input: {
                        source: $source
                        type: SEARCH
                        query: $name
                        page: $page
                    }
                ) {
                    hasNextPage
                    mangas {
                        id
                        title
                        thumbnailUrl
                        inLibrary
                    }
                }
            }
            """;

        Map<String, Object> variables = Map.of(
                "source", sourceId,
                "name", mangaName,
                "page", page
        );

        Map<String, Object> body = Map.of(
                "query", query,
                "variables", variables
        );

        return restClient.post()
                .uri("/api/graphql")
                .body(body)
                .retrieve()
                .body(String.class);
    }

    // 3. Consultar os detalhes de um manga
    public String getMangaDetails(int mangaId) {

        String query = """
            query GetMangaDetails($id: Int!) {
                manga(id: $id) {
                    id
                    title
                    author
                    artist
                    description
                    genre
                    status
                    thumbnailUrl
                    initialized
                    inLibrary
                }
            }
            """;

        Map<String, Object> variables = Map.of(
                "id", mangaId
        );

        Map<String, Object> body = Map.of(
                "query", query,
                "variables", variables
        );

        return restClient.post()
                .uri("/api/graphql")
                .body(body)
                .retrieve()
                .body(String.class);
    }

    // 4. Carregar os detalhes de um manga através da extensão
    public String fetchMangaDetails(int mangaId) {

        String query = """
            mutation FetchMangaDetails($id: Int!) {
                fetchMangaAndChapters(
                    input: {
                        id: $id
                        fetchManga: true
                        fetchChapters: false
                    }
                ) {
                    clientMutationId
                }
            }
            """;

        Map<String, Object> variables = Map.of(
                "id", mangaId
        );

        Map<String, Object> body = Map.of(
                "query", query,
                "variables", variables
        );

        return restClient.post()
                .uri("/api/graphql")
                .body(body)
                .retrieve()
                .body(String.class);
    }

    // 5. Consultar os capítulos de um manga
    public String getMangaChapters(int mangaId) {

        String query = """
            query GetMangaChapters($id: Int!) {
                manga(id: $id) {
                    id
                    title
                    chapters {
                        totalCount
                        nodes {
                            id
                            name
                            chapterNumber
                            sourceOrder
                            pageCount
                            isRead
                            isDownloaded
                            lastPageRead
                        }
                    }
                }
            }
            """;

        Map<String, Object> variables = Map.of(
                "id", mangaId
        );

        Map<String, Object> body = Map.of(
                "query", query,
                "variables", variables
        );

        return restClient.post()
                .uri("/api/graphql")
                .body(body)
                .retrieve()
                .body(String.class);
    }

    // 6. Carregar ou atualizar os capítulos através da extensão
    public String fetchMangaChapters(int mangaId) {

        String query = """
            mutation FetchMangaChapters($id: Int!) {
                fetchMangaAndChapters(
                    input: {
                        id: $id
                        fetchManga: false
                        fetchChapters: true
                    }
                ) {
                    clientMutationId
                }
            }
            """;

        Map<String, Object> variables = Map.of(
                "id", mangaId
        );

        Map<String, Object> body = Map.of(
                "query", query,
                "variables", variables
        );

        return restClient.post()
                .uri("/api/graphql")
                .body(body)
                .retrieve()
                .body(String.class);
    }


public String getChapterDetails(int chapterId) {

    String query = """
        query GetChapterDetails($id: Int!) {
            chapter(id: $id) {
                id
                name
                chapterNumber
                pageCount
                isRead
                isDownloaded
                lastPageRead
                mangaId
            }
        }
        """;

    Map<String, Object> variables = Map.of(
            "id", chapterId
    );

    Map<String, Object> body = Map.of(
            "query", query,
            "variables", variables
    );

    return restClient.post()
            .uri("/api/graphql")
            .body(body)
            .retrieve()
            .body(String.class);
}


public String fetchChapterPages(int chapterId) {

    String query = """
        mutation FetchChapterPages($chapterId: Int!) {
            fetchChapterPages(
                input: {
                    chapterId: $chapterId
                }
            ) {
                clientMutationId
            }
        }
        """;

    Map<String, Object> variables = Map.of(
            "chapterId", chapterId
    );

    Map<String, Object> body = Map.of(
            "query", query,
            "variables", variables
    );

    return restClient.post()
            .uri("/api/graphql")
            .body(body)
            .retrieve()
            .body(String.class);
}

public ResponseEntity<byte[]> getChapterPage(
        int mangaId,
        int chapterNumber,
        int page,
        String sourceId) {

    return restClient.get()
            .uri(uriBuilder -> uriBuilder
                    .path("/api/v1/manga/{mangaId}/chapter/{chapter}/page/{page}")
                    .queryParam("sourceId", sourceId)
                    .build(mangaId, chapterNumber, page))
            .retrieve()
            .toEntity(byte[].class);
}



}
