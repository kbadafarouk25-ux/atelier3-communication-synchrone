package esprit.canditature.exception;

/** Erreur métier traduite en HTTP 404 par GlobalExceptionHandler. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
