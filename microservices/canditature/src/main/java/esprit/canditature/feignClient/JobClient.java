package esprit.canditature.feignClient;

import esprit.canditature.dto.JobDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client HTTP déclaratif vers le microservice JOB (nom Eureka : JOB).
 * Aucune URL ni aucun port écrits en dur.
 */
@FeignClient(name = "JOB")
public interface JobClient {

    // chemin exact du contrôleur de job (@RequestMapping("/mic2/jobs"))
    @GetMapping("/mic2/jobs/{id}")
    JobDto findById(@PathVariable("id") Long id);
}
