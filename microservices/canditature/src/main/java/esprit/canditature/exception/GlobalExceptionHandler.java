package esprit.canditature.exception;

import esprit.canditature.dto.ApiError;
import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * Traduit les exceptions en réponses HTTP claires.
 *
 *  Erreurs métier :
 *    ResourceNotFoundException            -> 404
 *    ConflictException                    -> 409
 *    BadRequestException / validation     -> 400
 *
 *  Erreurs de la communication distante (OpenFeign) :
 *    FeignException.NotFound              -> 404  candidat ou job introuvable
 *    DecodeException                      -> 502  JSON reçu illisible pour le DTO
 *    RetryableException / FeignException  -> 503  service arrêté ou absent d'Eureka
 *
 * Spring choisit le handler le plus précis : NotFound et DecodeException (sous-classes
 * de FeignException) passent avant le handler générique FeignException.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ------------------------------------------------------------------ erreurs métier

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> notFound(ResourceNotFoundException e, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, e.getMessage(), req);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> conflict(ConflictException e, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, e.getMessage(), req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> integrity(DataIntegrityViolationException e, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "Ce candidat a déjà postulé à ce job", req);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> badRequest(BadRequestException e, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), req);
    }

    // @Valid : champ obligatoire manquant (candidateId, jobId, motivation)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalid(MethodArgumentNotValidException e, HttpServletRequest req) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + " : " + err.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return build(HttpStatus.BAD_REQUEST, message, req);
    }

    // JSON mal formé ou date au mauvais format (attendu : "2026-12-05")
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadableBody(HttpMessageNotReadableException e, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Corps JSON invalide (format de date attendu : AAAA-MM-JJ)", req);
    }

    // /applications/abc au lieu d'un nombre
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> typeMismatch(MethodArgumentTypeMismatchException e, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Paramètre invalide : " + e.getName(), req);
    }

    // ------------------------------------------------------------------ erreurs distantes (Feign)

    // CANDIDAT ou JOB a répondu 404
    @ExceptionHandler(FeignException.NotFound.class)
    public ResponseEntity<ApiError> remoteNotFound(FeignException.NotFound e, HttpServletRequest req) {
        String url = e.request() != null ? e.request().url() : "";
        return build(HttpStatus.NOT_FOUND, "Candidat ou job introuvable : " + url, req);
    }

    // le service a répondu, mais son JSON ne correspond pas au DTO
    @ExceptionHandler(DecodeException.class)
    public ResponseEntity<ApiError> remoteUnreadable(DecodeException e, HttpServletRequest req) {
        log.error("Réponse distante illisible", e);
        return build(HttpStatus.BAD_GATEWAY, "Réponse illisible d'un microservice distant : " + e.getMessage(), req);
    }

    // service arrêté : connexion refusée ou délai dépassé
    @ExceptionHandler(RetryableException.class)
    public ResponseEntity<ApiError> remoteDown(RetryableException e, HttpServletRequest req) {
        log.warn("Microservice distant injoignable : {}", e.getMessage());
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "Microservice CANDIDAT ou JOB injoignable : " + e.getMessage(), req);
    }

    // service absent d'Eureka ("Load balancer does not contain an instance...") ou autre erreur Feign
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ApiError> remoteUnavailable(FeignException e, HttpServletRequest req) {
        log.warn("Erreur Feign (status {}) : {}", e.status(), e.getMessage());
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "Microservice CANDIDAT ou JOB indisponible : " + e.getMessage(), req);
    }

    // ------------------------------------------------------------------ outil

    private ResponseEntity<ApiError> build(HttpStatus status, String message, HttpServletRequest req) {
        ApiError body = new ApiError(LocalDateTime.now(), status.value(), status.getReasonPhrase(),
                message, req.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }
}
