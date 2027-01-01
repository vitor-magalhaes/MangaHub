
package mangahub_backend.Client;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import mangahub_backend.Exception.SuwayomiException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class SuwayomiClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    // Construtor: configura a ligação ao Suwayomi
    public SuwayomiClient(
            @Value("${suwayomi.base-url}") String baseUrl,
            ObjectMapper objectMapper) {

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
        this.objectMapper = objectMapper;
    }

    // Executa um pedido GraphQL e devolve apenas o conteúdo de "data"
    private JsonNode execute(String query, Map<String, Object> variables) {

        String response = restClient.post()
                .uri("/api/graphql")
                .body(Map.of("query", query, "variables", variables))
                .retrieve()
                .body(String.class);

        return readData(response);
    }

    private JsonNode readData(String response) {

        JsonNode root = objectMapper.readTree(response == null ? "{}" : response);
        JsonNode errors = root.path("errors");

        if (!errors.isEmpty() && !isMissingManga(errors.path(0))) {
            throw new SuwayomiException(readableMessage(errors.path(0)));
        }

        return root.path("data");
    }

    // Um manga inexistente chega como erro de campo nulo, e não como null
    private static boolean isMissingManga(JsonNode error) {
        return error.path("path").size() == 1
                && error.path("path").path(0).asString("").equals("manga")
                && error.path("message").asString("").contains("non null type");
    }

    // O Suwayomi junta o stack trace à mensagem; só interessa a primeira linha
    private static String readableMessage(JsonNode error) {
        String message = error.path("message").asString("")
                .lines().findFirst().orElse("")
                .replaceFirst("^Exception while fetching data \\(.*?\\) : ", "")
                .strip();

        return message.isEmpty() ? "Erro desconhecido do Suwayomi." : message;
    }

    // 1. Pesquisar mangas numa extensão
    public JsonNode searchManga(String sourceId, String mangaName, int page) {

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

        return execute(query, variables).path("fetchSourceManga");
    }

    // 2. Consultar os detalhes de um manga
    public JsonNode getMangaDetails(int mangaId) {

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
                    meta {
                        key
                        value
                    }
                }
            }
            """;

        Map<String, Object> variables = Map.of(
                "id", mangaId
        );

        return execute(query, variables).path("manga");
    }

    // 3. Carregar os detalhes de um manga através da extensão
    public void fetchMangaDetails(int mangaId) {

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

        execute(query, variables);
    }

    // 4. Consultar os capítulos de um manga
    public JsonNode getMangaChapters(int mangaId) {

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
                            scanlator
                            uploadDate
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

        return execute(query, variables).path("manga");
    }

    // 5. Carregar ou atualizar os capítulos através da extensão
    public void fetchMangaChapters(int mangaId) {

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

        execute(query, variables);
    }

    // 6. Obter a capa de um manga
    public ResponseEntity<byte[]> getMangaCover(int mangaId) {

        return restClient.get()
                .uri("/api/v1/manga/{id}/thumbnail", mangaId)
                .retrieve()
                .toEntity(byte[].class);
    }

    // 7. Listar as fontes das extensões instaladas
    public JsonNode getSources() {

        String query = """
            query GetSources {
                sources {
                    nodes {
                        id
                        name
                        lang
                    }
                }
            }
            """;

        return execute(query, Map.of()).path("sources").path("nodes");
    }

    // 8. Listar os mangas da biblioteca
    public JsonNode getLibrary() {

        String query = """
            query GetLibrary {
                mangas(condition: { inLibrary: true }) {
                    nodes {
                        id
                        title
                        thumbnailUrl
                        unreadCount
                        source {
                            displayName
                        }
                    }
                }
            }
            """;

        return execute(query, Map.of()).path("mangas").path("nodes");
    }

    // 9. Listar os capítulos lidos, do mais recente para o mais antigo
    public JsonNode getHistory(int limit, int offset) {

        String query = """
            query GetHistory($limit: Int!, $offset: Int!) {
                chapters(
                    filter: { lastReadAt: { greaterThan: "0" } }
                    order: [
                        { by: LAST_READ_AT, byType: DESC }
                        { by: ID, byType: DESC }
                    ]
                    first: $limit
                    offset: $offset
                ) {
                    pageInfo {
                        hasNextPage
                    }
                    nodes {
                        id
                        name
                        lastReadAt
                        manga {
                            id
                            title
                            thumbnailUrl
                        }
                    }
                }
            }
            """;

        return execute(query, Map.of("limit", limit, "offset", offset))
                .path("chapters");
    }

    // 10. Pedir à extensão as páginas de um capítulo
    public JsonNode fetchChapterPages(int chapterId) {

        String query = """
            mutation FetchChapterPages($chapterId: Int!) {
                fetchChapterPages(input: { chapterId: $chapterId }) {
                    pages
                    chapter {
                        name
                        mangaId
                        sourceOrder
                        lastPageRead
                        isRead
                        manga {
                            title
                        }
                    }
                }
            }
            """;

        return execute(query, Map.of("chapterId", chapterId))
                .path("fetchChapterPages");
    }

    // 11. Obter a imagem de uma página; order é o sourceOrder do capítulo
    public ResponseEntity<byte[]> getChapterPage(
            int mangaId, int order, int page) {

        return restClient.get()
                .uri("/api/v1/manga/{mangaId}/chapter/{order}/page/{page}",
                        mangaId, order, page)
                .retrieve()
                .toEntity(byte[].class);
    }

    // 12. Guardar o progresso; nunca volta a marcar um capítulo como não lido
    public void updateChapterProgress(int chapterId, int page, boolean read) {

        String query = """
            mutation UpdateChapter($id: Int!, $patch: UpdateChapterPatchInput!) {
                updateChapter(input: { id: $id, patch: $patch }) {
                    clientMutationId
                }
            }
            """;

        Map<String, Object> patch = read
                ? Map.of("lastPageRead", page, "isRead", true)
                : Map.of("lastPageRead", page);

        execute(query, Map.of("id", chapterId, "patch", patch));
    }

    // 13. Guardar um valor nosso associado a um manga
    public void setMangaMeta(int mangaId, String key, String value) {

        String query = """
            mutation SetMangaMeta($meta: MangaMetaTypeInput!) {
                setMangaMeta(input: { meta: $meta }) {
                    clientMutationId
                }
            }
            """;

        execute(query, Map.of("meta", Map.of(
                "mangaId", mangaId, "key", key, "value", value)));
    }

    public void deleteMangaMeta(int mangaId, String key) {

        String query = """
            mutation DeleteMangaMeta($id: Int!, $key: String!) {
                deleteMangaMeta(input: { mangaId: $id, key: $key }) {
                    clientMutationId
                }
            }
            """;

        execute(query, Map.of("id", mangaId, "key", key));
    }

    // 14. Listar os capítulos da biblioteca encontrados mais recentemente
    public JsonNode getRecentChapters(int limit) {

        String query = """
            query GetRecentChapters($limit: Int!) {
                chapters(
                    filter: { inLibrary: { equalTo: true } }
                    order: [
                        { by: FETCHED_AT, byType: DESC }
                        { by: SOURCE_ORDER, byType: DESC }
                    ]
                    first: $limit
                ) {
                    nodes {
                        id
                        name
                        isRead
                        fetchedAt
                        manga {
                            id
                            title
                            thumbnailUrl
                            inLibraryAt
                        }
                    }
                }
            }
            """;

        return execute(query, Map.of("limit", limit))
                .path("chapters").path("nodes");
    }

    // 15. Procurar capítulos novos para a biblioteca
    public void updateLibrary() {

        String query = """
            mutation UpdateLibrary {
                updateLibrary(input: {}) {
                    clientMutationId
                }
            }
            """;

        execute(query, Map.of());
    }

    // 16. Dados para as estatísticas
    public JsonNode getReadChapters() {

        String query = """
            query GetReadChapters {
                chapters(condition: { isRead: true }) {
                    nodes {
                        id
                        mangaId
                        lastReadAt
                    }
                }
            }
            """;

        return execute(query, Map.of()).path("chapters").path("nodes");
    }

    public JsonNode getAllMangas() {

        String query = """
            query GetAllMangas {
                mangas {
                    nodes {
                        id
                        title
                        genre
                        thumbnailUrl
                        inLibrary
                        unreadCount
                        source {
                            displayName
                        }
                        meta {
                            key
                            value
                        }
                    }
                }
            }
            """;

        return execute(query, Map.of()).path("mangas").path("nodes");
    }

    // 17. Dados para o telemóvel guardar capítulos
    public JsonNode getLibraryWithChapters() {

        String query = """
            query GetLibraryWithChapters {
                mangas(condition: { inLibrary: true }) {
                    nodes {
                        id
                        title
                        author
                        artist
                        description
                        genre
                        status
                        thumbnailUrl
                        inLibrary
                        meta {
                            key
                            value
                        }
                        source {
                            displayName
                        }
                        chapters {
                            nodes {
                                id
                                name
                                chapterNumber
                                sourceOrder
                                scanlator
                                uploadDate
                                isRead
                                isDownloaded
                                lastPageRead
                                lastReadAt
                            }
                        }
                    }
                }
            }
            """;

        return execute(query, Map.of()).path("mangas").path("nodes");
    }

    public JsonNode getChapterProgress(int chapterId) {

        String query = """
            query GetChapterProgress($id: Int!) {
                chapter(id: $id) {
                    isRead
                    lastPageRead
                }
            }
            """;

        return execute(query, Map.of("id", chapterId)).path("chapter");
    }

    public JsonNode getUpdateStatus() {

        String query = """
            query GetUpdateStatus {
                libraryUpdateStatus {
                    jobsInfo {
                        isRunning
                        finishedJobs
                        totalJobs
                    }
                }
                lastUpdateTimestamp {
                    timestamp
                }
            }
            """;

        return execute(query, Map.of());
    }

    // 18. Biblioteca e capítulos marcados à mão
    public void setInLibrary(int mangaId, boolean inLibrary) {

        String query = """
            mutation UpdateManga($id: Int!, $inLibrary: Boolean!) {
                updateManga(input: { id: $id, patch: { inLibrary: $inLibrary } }) {
                    clientMutationId
                }
            }
            """;

        execute(query, Map.of("id", mangaId, "inLibrary", inLibrary));
    }

    public void setChaptersRead(List<Integer> chapterIds, boolean read) {

        String query = """
            mutation UpdateChapters($ids: [Int!]!, $patch: UpdateChapterPatchInput!) {
                updateChapters(input: { ids: $ids, patch: $patch }) {
                    clientMutationId
                }
            }
            """;

        Map<String, Object> patch = read
                ? Map.of("isRead", true)
                : Map.of("isRead", false, "lastPageRead", 0);

        execute(query, Map.of("ids", chapterIds, "patch", patch));
    }

    // 19. Cópias de segurança da biblioteca, com scores e progresso
    public byte[] createBackup() {

        String query = """
            mutation CreateBackup {
                createBackup(input: { flags: {
                    includeCategories: true
                    includeChapters: true
                    includeClientData: true
                    includeHistory: true
                    includeManga: true
                    includeTracking: true
                    includeServerSettings: false
                } }) {
                    url
                }
            }
            """;

        String url = execute(query, Map.of())
                .path("createBackup").path("url").asString();

        return restClient.get().uri(url).retrieve().body(byte[].class);
    }

    // Devolve o identificador a usar em getRestoreState
    public String restoreBackup(byte[] backup) {

        String query = """
            mutation RestoreBackup($backup: Upload!) {
                restoreBackup(input: { backup: $backup }) {
                    id
                }
            }
            """;

        // Formato dos envios de ficheiros por GraphQL: a variável vai a null e
        // "map" diz que ficheiro ocupa o lugar dela
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("operations", objectMapper.writeValueAsString(
                Map.of("query", query,
                        "variables", Collections.singletonMap("backup", null))));
        form.add("map", "{\"0\":[\"variables.backup\"]}");
        form.add("0", new ByteArrayResource(backup) {
            @Override
            public String getFilename() {
                return "mangahub.tachibk";
            }
        });

        String response = restClient.post()
                .uri("/api/graphql")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .body(String.class);

        return readData(response).path("restoreBackup").path("id").asString();
    }

    public String getRestoreState(String id) {

        String query = """
            query GetRestoreState($id: String!) {
                restoreStatus(id: $id) {
                    state
                }
            }
            """;

        return execute(query, Map.of("id", id))
                .path("restoreStatus").path("state").asString("");
    }

    // O que identifica um capítulo mesmo numa instalação nova
    public JsonNode getChapterIdentities(List<Integer> chapterIds) {
        return findIdentities("id", "Int", chapterIds);
    }

    public JsonNode findChaptersByUrl(List<String> urls) {
        return findIdentities("url", "String", urls);
    }

    private JsonNode findIdentities(String field, String type, List<?> values) {

        String query = """
            query GetChapterIdentities($values: [%s!]) {
                chapters(filter: { %s: { in: $values } }) {
                    nodes {
                        id
                        url
                        manga {
                            id
                            url
                            sourceId
                        }
                    }
                }
            }
            """.formatted(type, field);

        return execute(query, Map.of("values", values))
                .path("chapters").path("nodes");
    }
}
