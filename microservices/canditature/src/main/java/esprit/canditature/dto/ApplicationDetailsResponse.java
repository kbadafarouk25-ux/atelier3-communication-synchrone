package esprit.canditature.dto;

import esprit.canditature.entity.Application;

import java.time.LocalDate;

/**
 * Candidature enrichie : données stockées par candidature
 * + le candidat (lu dans CANDIDAT) + le job (lu dans JOB), via OpenFeign.
 */
public record ApplicationDetailsResponse(
        Long id,
        String motivation,
        LocalDate applicationDate,
        Candidate candidate,
        JobDto job
) {
    public static ApplicationDetailsResponse from(Application a, Candidate candidate, JobDto job) {
        return new ApplicationDetailsResponse(a.getId(), a.getMotivation(), a.getApplicationDate(), candidate, job);
    }
}
