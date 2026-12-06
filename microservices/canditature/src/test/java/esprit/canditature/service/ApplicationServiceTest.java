package esprit.canditature.service;

import esprit.canditature.dto.ApplicationDetailsResponse;
import esprit.canditature.dto.ApplicationRequest;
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
import feign.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests des règles métier de ApplicationService.
 * CANDIDAT, JOB et la base sont remplacés par des mocks : aucun service à démarrer.
 */
class ApplicationServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    private ApplicationRepository repository;
    private CandidatClient candidatClient;
    private JobClient jobClient;
    private ApplicationService service;

    private final Candidate candidate = new Candidate(1L, "Badia", "Abouhdid", "badia@example.com", null);
    private final JobDto openJob = new JobDto(1L, "Java Spring Boot Developer", "Microservices", true, TODAY);
    private final JobDto closedJob = new JobDto(4L, "Data Engineer", "Pipelines", false, TODAY);

    @BeforeEach
    void setUp() {
        repository = mock(ApplicationRepository.class);
        candidatClient = mock(CandidatClient.class);
        jobClient = mock(JobClient.class);
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new ApplicationService(repository, candidatClient, jobClient, clock);

        // saveAndFlush renvoie la candidature avec un id, comme la base
        when(repository.saveAndFlush(any(Application.class))).thenAnswer(inv -> {
            Application a = inv.getArgument(0);
            a.setId(10L);
            return a;
        });
    }

    private static FeignException.NotFound remote404(String url) {
        Request request = Request.create(Request.HttpMethod.GET, url, Collections.emptyMap(),
                null, StandardCharsets.UTF_8, null);
        return new FeignException.NotFound("404 Not Found", request, null, Collections.emptyMap());
    }

    @Test
    void postuler_ok_utilise_la_date_du_jour_par_defaut() {
        when(candidatClient.findById(1L)).thenReturn(candidate);
        when(jobClient.findById(1L)).thenReturn(openJob);
        when(repository.existsByCandidateIdAndJobId(1L, 1L)).thenReturn(false);

        ApplicationDetailsResponse response = service.apply(new ApplicationRequest(1L, 1L, "  Motivé  ", null));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.applicationDate()).isEqualTo(TODAY);
        assertThat(response.motivation()).isEqualTo("Motivé");
        assertThat(response.candidate()).isEqualTo(candidate);
        assertThat(response.job()).isEqualTo(openJob);
    }

    @Test
    void regle1_candidat_inexistant_404() {
        when(candidatClient.findById(99L)).thenThrow(remote404("http://CANDIDAT/mic1/candidates/99"));

        assertThatThrownBy(() -> service.apply(new ApplicationRequest(99L, 1L, "Motivé", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Candidat 99");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void regle2_job_inexistant_404() {
        when(candidatClient.findById(1L)).thenReturn(candidate);
        when(jobClient.findById(99L)).thenThrow(remote404("http://JOB/mic2/jobs/99"));

        assertThatThrownBy(() -> service.apply(new ApplicationRequest(1L, 99L, "Motivé", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Job 99");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void regle3_job_ferme_409() {
        when(candidatClient.findById(1L)).thenReturn(candidate);
        when(jobClient.findById(4L)).thenReturn(closedJob);

        assertThatThrownBy(() -> service.apply(new ApplicationRequest(1L, 4L, "Motivé", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("n'est plus disponible");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void regle4_deuxieme_candidature_au_meme_job_409() {
        when(candidatClient.findById(1L)).thenReturn(candidate);
        when(jobClient.findById(1L)).thenReturn(openJob);
        when(repository.existsByCandidateIdAndJobId(1L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.apply(new ApplicationRequest(1L, 1L, "Motivé", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("déjà postulé");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void regle5_date_dans_le_futur_400_sans_appel_distant() {
        assertThatThrownBy(() -> service.apply(new ApplicationRequest(1L, 1L, "Motivé", TODAY.plusDays(1))))
                .isInstanceOf(BadRequestException.class);
        verifyNoInteractions(candidatClient, jobClient);
    }

    @Test
    void date_du_jour_acceptee() {
        when(candidatClient.findById(1L)).thenReturn(candidate);
        when(jobClient.findById(1L)).thenReturn(openJob);

        ApplicationDetailsResponse response = service.apply(new ApplicationRequest(1L, 1L, "Motivé", TODAY));

        assertThat(response.applicationDate()).isEqualTo(TODAY);
    }

    @Test
    void modifier_avec_date_future_400() {
        Application existing = new Application(1L, 1L, "Motivé", TODAY);
        existing.setId(10L);
        when(repository.findById(10L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.update(10L, new ApplicationUpdateRequest(null, TODAY.plusDays(3))))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void modifier_la_motivation() {
        Application existing = new Application(1L, 1L, "Ancienne", TODAY.minusDays(2));
        existing.setId(10L);
        when(repository.findById(10L)).thenReturn(Optional.of(existing));
        when(repository.save(any(Application.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.update(10L, new ApplicationUpdateRequest("Nouvelle motivation", null));

        assertThat(response.motivation()).isEqualTo("Nouvelle motivation");
        assertThat(response.applicationDate()).isEqualTo(TODAY.minusDays(2));
    }

    @Test
    void supprimer_une_candidature_inexistante_404() {
        when(repository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(99L)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).deleteById(any());
    }
}
