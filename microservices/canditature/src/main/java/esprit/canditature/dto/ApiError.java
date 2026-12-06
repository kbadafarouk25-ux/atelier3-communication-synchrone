package esprit.canditature.dto;

import java.time.LocalDateTime;

/** Corps JSON renvoyé pour toutes les erreurs (400, 404, 409, 502, 503). */
public record ApiError(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path
) {
}
