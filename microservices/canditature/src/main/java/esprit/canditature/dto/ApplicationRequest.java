package esprit.canditature.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Corps du POST /mic3/candidature/applications :
 * {"candidateId": 1, "jobId": 1, "motivation": "...", "applicationDate": "2026-12-05"}
 * applicationDate est facultative (date du jour par défaut).
 */
public record ApplicationRequest(
        @NotNull(message = "candidateId est obligatoire")
        Long candidateId,

        @NotNull(message = "jobId est obligatoire")
        Long jobId,

        @NotBlank(message = "motivation est obligatoire")
        String motivation,

        LocalDate applicationDate
) {
}
