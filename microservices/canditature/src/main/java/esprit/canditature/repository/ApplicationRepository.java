package esprit.canditature.repository;

import esprit.canditature.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    // règle 4 : un candidat ne peut postuler qu'une seule fois au même job
    boolean existsByCandidateIdAndJobId(Long candidateId, Long jobId);

    // filtres optionnels de GET /applications
    List<Application> findByCandidateId(Long candidateId);

    List<Application> findByJobId(Long jobId);

    List<Application> findByCandidateIdAndJobId(Long candidateId, Long jobId);
}
