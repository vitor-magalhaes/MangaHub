package mangahub_backend.Exception;

// O Suwayomi respondeu, mas com um erro (por exemplo, falha da extensão)
public class SuwayomiException extends RuntimeException {

    public SuwayomiException(String message) {
        super(message);
    }
}
