package esprit.canditature.controller;

import esprit.canditature.dto.ApplicationDetailsResponse;
import esprit.canditature.dto.ApplicationRequest;
import esprit.canditature.dto.ApplicationResponse;
import esprit.canditature.dto.ApplicationUpdateRequest;
import esprit.canditature.dto.Candidate;
import esprit.canditature.dto.JobDto;
import esprit.canditature.feignClient.CandidatClient;
import esprit.canditature.feignClient.JobClient;
import esprit.canditature.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/mic3/candidature")
public class ApplicationController {

    private final CandidatClient candidatClient;
    private final JobClient jobClient;
    private final ApplicationService applicationService;

    public ApplicationController(CandidatClient candidatClient, JobClient jobClient,
                                 ApplicationService applicationService) {
        this.candidatClient = candidatClient;
        this.jobClient = jobClient;
        this.applicationService = applicationService;
    }

    @GetMapping("/hello")
    public String sayHello() {
        return "Hello Im microservice 3!";
    }

    // ------------------------------------------------------------------ démonstration OpenFeign

    /** GET /mic3/candidature/candidat/1 -> Feign : GET http://CANDIDAT/mic1/candidates/1 */
    @GetMapping("/candidat/{id}")
    public Candidate getCandidat(@PathVariable("id") Long id) {
        return candidatClient.findById(id);
    }

    /** GET /mic3/candidature/job/1 -> Feign : GET http://JOB/mic2/jobs/1 */
    @GetMapping("/job/{id}")
    public JobDto getJob(@PathVariable("id") Long id) {
        return jobClient.findById(id);
    }

    // ------------------------------------------------------------------ candidatures

    /** Liste des candidatures, filtres optionnels : ?candidateId=1&jobId=2 */
    @GetMapping("/applications")
    public List<ApplicationResponse> findAll(@RequestParam(required = false) Long candidateId,
                                             @RequestParam(required = false) Long jobId) {
        return applicationService.findAll(candidateId, jobId);
    }

    /** Une candidature enrichie avec le candidat et le job (2 appels Feign). */
    @GetMapping("/applications/{id}")
    public ApplicationDetailsResponse findById(@PathVariable("id") Long id) {
        return applicationService.findDetails(id);
    }

    /** Postuler à un job (règles 1 à 5) -> 201 Created. */
    @PostMapping("/applications")
    public ResponseEntity<ApplicationDetailsResponse> apply(@Valid @RequestBody ApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(applicationService.apply(request));
    }

    /** Modifier la motivation et/ou la date. */
    @PutMapping("/applications/{id}")
    public ApplicationResponse update(@PathVariable("id") Long id,
                                      @RequestBody ApplicationUpdateRequest request) {
        return applicationService.update(id, request);
    }

    /** Retirer une candidature -> 204 No Content. */
    @DeleteMapping("/applications/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        applicationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
