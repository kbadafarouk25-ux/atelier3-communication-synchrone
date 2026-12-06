package esprit.canditature.exception;

/** Erreur métier traduite en HTTP 409 par GlobalExceptionHandler. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
