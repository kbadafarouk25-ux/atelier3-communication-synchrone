package esprit.canditature.service;

import esprit.canditature.dto.ApplicationDetailsResponse;
import esprit.canditature.dto.ApplicationRequest;
import esprit.canditature.dto.ApplicationResponse;
import esprit.canditature.dto.ApplicationUpdateRequest;
import esprit.canditature.dto.Candidate;
import esprit.canditature.dto.JobDto;
import esprit.canditature.entity.Application;
import esprit.canditature.exception.BadRequestException;
import esprit.canditature.exception.ConflictException;
import esprit.canditature.exception.ResourceNotFoundException;
import esprit.canditature.feignClient.CandidatClient;
import esprit.canditature.feignClient.JobClient;
import esprit.canditature.repository.ApplicationRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class ApplicationService {

    private final ApplicationRepository repository;
    private final CandidatClient candidatClient;
    private final JobClient jobClient;
    private final Clock clock;

    @Autowired
    public ApplicationService(ApplicationRepository repository, CandidatClient candidatClient, JobClient jobClient) {
        this(repository, candidatClient, jobClient, Clock.systemDefaultZone());
    }

    // constructeur utilisé par les tests pour fixer la date du jour
    ApplicationService(ApplicationRepository repository, CandidatClient candidatClient, JobClient jobClient, Clock clock) {
        this.repository = repository;
        this.candidatClient = candidatClient;
        this.jobClient = jobClient;
        this.clock = clock;
    }

    /**
     * Postuler à un job. Règles :
     * 1. le candidat doit exister (CANDIDAT)            sinon 404
     * 2. le job doit exister (JOB)                      sinon 404
     * 3. le job doit être disponible                    sinon 409
     * 4. une seule candidature par (candidat, job)      sinon 409
     * 5. applicationDate ne peut pas être dans le futur sinon 400
     * La règle 5 est vérifiée en premier : elle n'a besoin d'aucun appel distant.
     */
    public ApplicationDetailsResponse apply(ApplicationRequest request) {
        LocalDate today = LocalDate.now(clock);
        LocalDate date = request.applicationDate() != null ? request.applicationDate() : today;
        checkNotInFuture(date, today);                                        // règle 5

        Candidate candidate = fetchCandidate(request.candidateId());          // règle 1
        JobDto job = fetchJob(request.jobId());                               // règle 2

        if (!job.available()) {                                               // règle 3
            throw new ConflictException("Le job " + job.id() + " n'est plus disponible");
        }
        if (repository.existsByCandidateIdAndJobId(request.candidateId(), request.jobId())) { // règle 4
            throw new ConflictException("Le candidat " + request.candidateId()
                    + " a déjà postulé au job " + request.jobId());
        }

        Application application = new Application(request.candidateId(), request.jobId(),
                request.motivation().trim(), date);
        try {
            application = repository.saveAndFlush(application);
        } catch (DataIntegrityViolationException e) {
            // deux POST simultanés : la contrainte d'unicité de la base joue le rôle de la règle 4
            throw new ConflictException("Le candidat " + request.candidateId()
                    + " a déjà postulé au job " + request.jobId());
        }
        return ApplicationDetailsResponse.from(application, candidate, job);
    }

    /** Liste des candidatures, filtres optionnels candidateId et jobId (aucun appel distant). */
    public List<ApplicationResponse> findAll(Long candidateId, Long jobId) {
        List<Application> applications;
        if (candidateId != null && jobId != null) {
            applications = repository.findByCandidateIdAndJobId(candidateId, jobId);
        } else if (candidateId != null) {
            applications = repository.findByCandidateId(candidateId);
        } else if (jobId != null) {
            applications = repository.findByJobId(jobId);
        } else {
            applications = repository.findAll();
        }
        return applications.stream().map(ApplicationResponse::from).toList();
    }

    /** Une candidature enrichie avec le candidat et le job : 2 appels Feign. */
    public ApplicationDetailsResponse findDetails(Long id) {
        Application application = getOrThrow(id);
        Candidate candidate = fetchCandidate(application.getCandidateId());
        JobDto job = fetchJob(application.getJobId());
        return ApplicationDetailsResponse.from(application, candidate, job);
    }

    /** Modifier la motivation et/ou la date. Un champ null n'est pas modifié. */
    public ApplicationResponse update(Long id, ApplicationUpdateRequest request) {
        Application application = getOrThrow(id);
        if (request.motivation() == null && request.applicationDate() == null) {
            throw new BadRequestException("Rien à modifier : fournir motivation et/ou applicationDate");
        }
        if (request.motivation() != null) {
            if (request.motivation().isBlank()) {
                throw new BadRequestException("motivation ne peut pas être vide");
            }
            application.setMotivation(request.motivation().trim());
        }
        if (request.applicationDate() != null) {
            checkNotInFuture(request.applicationDate(), LocalDate.now(clock)); // règle 5
            application.setApplicationDate(request.applicationDate());
        }
        return ApplicationResponse.from(repository.save(application));
    }

    /** Retirer une candidature. */
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Candidature " + id + " introuvable");
        }
        repository.deleteById(id);
    }

    // ------------------------------------------------------------------ outils

    private Application getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature " + id + " introuvable"));
    }

    private void checkNotInFuture(LocalDate date, LocalDate today) {
        if (date.isAfter(today)) {
            throw new BadRequestException("applicationDate (" + date + ") ne peut pas être dans le futur");
        }
    }

    // CANDIDAT répond 404 -> FeignException.NotFound -> message clair "Candidat X introuvable"
    private Candidate fetchCandidate(Long candidateId) {
        try {
            return candidatClient.findById(candidateId);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Candidat " + candidateId + " introuvable dans CANDIDAT");
        }
    }

    private JobDto fetchJob(Long jobId) {
        try {
            return jobClient.findById(jobId);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Job " + jobId + " introuvable dans JOB");
        }
    }
}
