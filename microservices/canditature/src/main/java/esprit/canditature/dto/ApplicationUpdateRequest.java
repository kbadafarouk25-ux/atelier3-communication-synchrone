package esprit.canditature.dto;

import java.time.LocalDate;

/**
 * Corps du PUT /mic3/candidature/applications/{id} :
 * on peut modifier la motivation, la date, ou les deux.
 * Un champ absent (null) n'est pas modifié.
 */
public record ApplicationUpdateRequest(
        String motivation,
        LocalDate applicationDate
) {
}
