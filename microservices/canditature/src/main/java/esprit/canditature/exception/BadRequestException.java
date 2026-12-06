package esprit.canditature.exception;

/** Erreur métier traduite en HTTP 400 par GlobalExceptionHandler. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
