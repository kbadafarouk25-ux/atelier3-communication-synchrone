package esprit.canditature.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * Copie du JSON renvoyé par le microservice job pour GET /mic2/jobs/{id} :
 * {"id":1,"name":"Java Spring Boot Developer","description":"...","available":true,
 *  "date":"2026-09-01","category":{...}}
 *
 * Les noms des composants sont exactement les clés du JSON.
 * "category" n'est pas utile ici : elle est ignorée (ignoreUnknown = true).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JobDto(
        Long id,
        String name,
        String description,
        boolean available,
        LocalDate date
) {
}
