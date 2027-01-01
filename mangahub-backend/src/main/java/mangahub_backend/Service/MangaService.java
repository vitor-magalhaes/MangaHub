package mangahub_backend.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import mangahub_backend.Client.SuwayomiClient;
import org.springframework.stereotype.Service;

@Service
public class MangaService {

    private final SuwayomiClient client;
    private final ObjectMapper objectMapper;

    public MangaService(SuwayomiClient client, ObjectMapper objectMapper) {
        this.client = client;
        this.objectMapper = objectMapper;
    }

    public String getMangaDetails(int mangaId) {

        try {
            // 1. Consultar os detalhes existentes
            String response = client.getMangaDetails(mangaId);

            // 2. Converter a resposta JSON numa estrutura Java
            JsonNode root = objectMapper.readTree(response);
            JsonNode manga = root.path("data").path("manga");

            if (manga.isMissingNode() || manga.isNull()) {
                return response;
            }

            // 3. Verificar se os detalhes já foram carregados
            boolean initialized = manga.path("initialized").asBoolean();

            if (!initialized) {

                // 4. Pedir ao Suwayomi para carregar os detalhes
                String fetchResponse = client.fetchMangaDetails(mangaId);

                JsonNode fetchRoot = objectMapper.readTree(fetchResponse);

                if (fetchRoot.hasNonNull("errors")) {
                    return fetchResponse;
                }

                // 5. Consultar novamente os dados atualizados
                response = client.getMangaDetails(mangaId);
            }

            return response;

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Erro ao obter detalhes do manga " + mangaId, e
            );
        }
    }


public String getMangaChapters(int mangaId) {

    try {
        // 1. Consultar os capítulos já guardados
        String response = client.getMangaChapters(mangaId);

        JsonNode root = objectMapper.readTree(response);
        JsonNode manga = root.path("data").path("manga");

        // 2. Verificar se o manga existe
        if (manga.isMissingNode() || manga.isNull()) {
            return response;
        }

        // 3. Consultar a quantidade de capítulos
        int totalChapters = manga.path("chapters")
                                 .path("totalCount")
                                 .asInt();

        // 4. Se não existirem capítulos, carregá-los da extensão
        if (totalChapters == 0) {

            String fetchResponse = client.fetchMangaChapters(mangaId);

            JsonNode fetchRoot = objectMapper.readTree(fetchResponse);

            if (fetchRoot.hasNonNull("errors")) {
                return fetchResponse;
            }

            // 5. Consultar novamente a lista atualizada
            response = client.getMangaChapters(mangaId);
        }

        return response;

    } catch (Exception e) {
        throw new IllegalStateException(
                "Erro ao obter capítulos do manga " + mangaId, e
        );
    }
}

}
