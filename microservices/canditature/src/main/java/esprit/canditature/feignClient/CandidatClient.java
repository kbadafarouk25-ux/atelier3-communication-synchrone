package esprit.canditature.feignClient;

import esprit.canditature.dto.Candidate;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client HTTP déclaratif vers le microservice CANDIDAT.
 * name = nom du service dans Eureka : ni hôte ni port écrits en dur.
 * Eureka + Spring Cloud LoadBalancer remplacent CANDIDAT par l'adresse d'une instance.
 */
@FeignClient(name = "CANDIDAT")
public interface CandidatClient {

    // chemin exact du contrôleur de candidat
    @GetMapping("/mic1/candidates/{id}")
    Candidate findById(@PathVariable("id") Long id);
}
