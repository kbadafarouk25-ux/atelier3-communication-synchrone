# Microservice candidature – Atelier 3 : communication synchrone avec Eureka et OpenFeign

**Module :** Applications Web Distribuées (AWD) · **Année universitaire :** 2026-2027

## Rôle

Le microservice **candidature** permet à un candidat de **postuler à une offre d'emploi**.

Une candidature relie un candidat et un job, mais ces deux objets appartiennent à d'autres microservices :

| Composant | Port | Nom Eureka | Rôle | Stockage |
|---|---|---|---|---|
| Eureka Server (`discovery`) | 8761 | – | Annuaire des services | – |
| candidat | 8081 | `CANDIDAT` | Fournisseur : renvoie un candidat par id | H2 |
| job | 8082 | `JOB` | Fournisseur : renvoie une offre par id | MySQL (`job_db`) |
| **candidature** | **8085** | **`CANDITATURE`** | Consommateur : appelle candidat et job avec OpenFeign | H2 (`./data/candidature_db`) |

candidature ne stocke que `candidateId` et `jobId`. Il lit le candidat et le job **par HTTP avec OpenFeign**, en retrouvant les services **par leur nom dans Eureka**. Aucune URL ni aucun port ne sont écrits en dur.

```mermaid
flowchart LR
    U["Client (Postman)"] -->|/mic3/candidature/applications| CA["candidature :8085"]
    CA --> DB[("H2 candidature_db")]
    CA -->|"Feign : GET http://CANDIDAT/mic1/candidates/{id}"| C["candidat :8081"]
    CA -->|"Feign : GET http://JOB/mic2/jobs/{id}"| J["job :8082"]
    C -.->|register| E["Eureka :8761"]
    J -.->|register| E
    CA -.->|register + fetch registry| E
```

### Déroulement d'un appel Feign

1. **Appel Java :** le service appelle `candidatClient.findById(1)`.
2. **Feign :** il construit la requête `GET http://CANDIDAT/mic1/candidates/1`.
3. **Load balancer :** Spring Cloud LoadBalancer lit le cache local du registre Eureka et remplace `CANDIDAT` par l'adresse d'une instance (par exemple `192.168.1.10:8081`).
4. **Appel direct :** la requête part directement vers l'instance. La réponse JSON est convertie en DTO (`Candidate`).

## Technologies

Java 17 · Spring Boot 3.2.5 · Spring Cloud 2023.0.4 · Eureka Client · OpenFeign · Spring Data JPA · H2 · Bean Validation

## Structure

```
src/main/java/esprit/canditature
├── CanditatureApplication.java        @EnableDiscoveryClient + @EnableFeignClients
├── controller/ApplicationController   endpoints /mic3/candidature/...
├── service/ApplicationService         règles métier 1 à 5 + appels Feign
├── feignClient/
│   ├── CandidatClient                 @FeignClient(name = "CANDIDAT") → GET /mic1/candidates/{id}
│   └── JobClient                      @FeignClient(name = "JOB")      → GET /mic2/jobs/{id}
├── entity/Application                 id, candidateId, jobId, motivation, applicationDate
│                                      + contrainte d'unicité (candidate_id, job_id)
├── repository/ApplicationRepository
├── dto/                               Candidate, Address, JobDto (JSON distants)
│                                      ApplicationRequest / UpdateRequest / Response / DetailsResponse, ApiError
└── exception/                         GlobalExceptionHandler + exceptions métier
```

## Règles métier (POST)

| # | Règle | Sinon |
|---|---|---|
| 1 | Le candidat doit exister (appel `CandidatClient`) | **404** |
| 2 | Le job doit exister (appel `JobClient`) | **404** |
| 3 | Le job doit être disponible (`available = true`) | **409** |
| 4 | Un candidat ne postule qu'une fois au même job (contrôle + contrainte d'unicité en base) | **409** |
| 5 | `applicationDate` ne peut pas être dans le futur (date du jour par défaut) | **400** |

`motivation` est obligatoire : sans elle, la réponse est **400**.

## Gestion des erreurs distantes

| Situation | Exception | Réponse |
|---|---|---|
| Candidat ou job introuvable | `FeignException.NotFound` | **404** Not Found |
| Service arrêté ou absent d'Eureka | `RetryableException` / `FeignException` | **503** Service Unavailable |
| Réponse JSON illisible pour le DTO | `DecodeException` | **502** Bad Gateway |

Toutes les erreurs renvoient le même format JSON :

```json
{ "timestamp": "2026-12-05T23:40:00", "status": 409, "error": "Conflict",
  "message": "Le candidat 1 a déjà postulé au job 1", "path": "/mic3/candidature/applications" }
```

## API

Base : `http://localhost:8085/mic3/candidature`

| Méthode | URL | Description |
|---|---|---|
| GET | `/applications` | Liste des candidatures (filtres optionnels `?candidateId=` et `?jobId=`) |
| GET | `/applications/{id}` | Une candidature enrichie avec le candidat et le job (2 appels Feign) |
| POST | `/applications` | Postuler à un job (règles 1 à 5) → **201** |
| PUT | `/applications/{id}` | Modifier la motivation et/ou la date |
| DELETE | `/applications/{id}` | Retirer une candidature → **204** |
| GET | `/candidat/{id}` | Démo Feign : lire un candidat dans CANDIDAT |
| GET | `/job/{id}` | Démo Feign : lire un job dans JOB |
| GET | `/hello` | Vérifier que le service répond |

Exemple de corps pour un POST :

```json
{ "candidateId": 1, "jobId": 1, "motivation": "Je souhaite rejoindre une équipe Spring Cloud." }
```

`applicationDate` est facultative, au format `"2026-12-05"`.

## Lancer le projet

**Ordre de démarrage :** MySQL → Eureka (`discovery`) → candidat et job → candidature.

1. **MySQL :** créer la base de job une fois avec `mysql -u root -p < job/database/job_db.sql`. Ce script ajoute 5 jobs ; le job 4 est fermé.
2. **Eureka :** démarrer `discovery`, puis ouvrir http://localhost:8761.
3. **candidat et job :** démarrer les deux services.
4. **candidature :** dans ce dossier, lancer `./mvnw spring-boot:run` (sous Windows : `.\mvnw.cmd spring-boot:run`). On peut aussi lancer `CanditatureApplication` depuis IntelliJ.

Attendre que **CANDIDAT**, **JOB** et **CANDITATURE** apparaissent dans le dashboard Eureka, ce qui peut prendre jusqu'à 30 s.

> candidat utilise une base H2 en mémoire, vide à chaque démarrage. Il faut d'abord créer un candidat (étape 0 ci-dessous).

## Tests (Postman ou curl)

Le fichier `Atelier3-candidature.postman_collection.json` contient toutes les requêtes, dans l'ordre.

```bash
# 0. Créer un candidat dans candidat (il reçoit l'id 1)
curl -X POST http://localhost:8081/mic1/candidates -H "Content-Type: application/json" \
  -d '{"firstname":"Badia","lastname":"Abouhdid","email":"badia@example.com","address":{"street":"Avenue Habib Bourguiba","houseNumber":"12B","zipCode":"1001"}}'

# Démo Feign
curl http://localhost:8085/mic3/candidature/candidat/1
```

| N° | Scénario | Requête | Résultat attendu |
|---|---|---|---|
| 1 | Postuler avec un candidat et un job existants | `POST /applications` `{"candidateId":1,"jobId":1,"motivation":"..."}` | **201 Created** |
| 2 | Postuler une deuxième fois au même job | même POST | **409 Conflict** |
| 3 | Fermer le job, puis postuler | `PATCH http://localhost:8082/mic2/jobs/2/availability?available=false`, puis POST avec `jobId: 2` | **409 Conflict** |
| 4 | Postuler avec un `candidateId` inexistant | POST avec `"candidateId": 99` | **404 Not Found** |
| 5 | Arrêter candidat, attendre son retrait d'Eureka, puis postuler | POST avec `jobId: 3` | **503 Service Unavailable** |
| 6 | Observer la console de candidature | tout appel | lignes `---> GET http://CANDIDAT/...` |

> Le contrôleur de job est sur `/mic2/jobs` (et non `/api/jobs`). Les URL ci-dessus en tiennent compte.

Les tests unitaires des règles métier se lancent sans démarrer aucun service :

```bash
./mvnw test
```

## Livrables

- [x] Microservice candidature enregistré dans Eureka (`CANDITATURE`)
- [x] `CandidatClient` et `JobClient` sans URL en dur
- [x] Endpoints `/mic3/candidature/applications` avec règles métier et codes d'erreur
- [ ] Captures : dashboard Eureka (CANDIDAT, JOB, CANDITATURE), un POST 201, un cas 409 (dossier `captures/`)
