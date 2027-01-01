package mangahub_backend.Exception;

public class MangaNotFoundException extends RuntimeException {

    public MangaNotFoundException(int mangaId) {
        super("O manga " + mangaId + " não existe.");
    }
}
