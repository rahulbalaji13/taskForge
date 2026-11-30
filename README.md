# TaskForge

TaskForge is a Spring Boot job-processing and workflow service with a transactional database queue, concurrent workers, retries, dead-letter handling, and an operations dashboard.

## Architecture

```text
                         +-----------------------------+
 Browser / API clients ->| REST API + Dashboard :8080  |
                         +--------------+--------------+
                                        |
                   +--------------------+--------------------+
                   |                                         |
          +--------v---------+                     +---------v---------+
          | PostgreSQL / H2  |<---- Worker pool -->| Job handlers      |
          | Jobs + Outbox    |                     | report, email,    |
          +--------+---------+                     | document, AI, test|
                   |                               +-------------------+
             Outbox publisher
                   |
            +------v-------+        +-------------------------+
            | RabbitMQ     |        | Redis: idempotency cache |
            | work + DLQ   |        | and API rate limits      |
            +--------------+        +-------------------------+

            Prometheus :9090 ----> Grafana :3000
```

In the `local` profile the H2 in-memory database backs jobs, workers, and the outbox; local worker polling and in-memory idempotency/rate-limit adapters require no Docker services. The `prod` profile uses PostgreSQL, RabbitMQ, and Redis. The database remains the source of truth for job claims and idempotency in both modes.

## Requirements

- Java 27 (the version declared in `pom.xml`)
- Maven Wrapper included in this repository
- Docker Desktop only for the full production-style stack

The project currently declares Spring Boot 4.2.0 and Java 27. Run the wrapper from PowerShell:

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

The application defaults to the `local` profile and is served at `http://localhost:8080`. To use a locally installed PostgreSQL instead of H2, set `SPRING_PROFILES_ACTIVE=prod` and provide database settings. RabbitMQ is opt-in in the `prod` profile: set `TASKFORGE_MESSAGING_RABBIT_ENABLED=true` only when a broker is configured; workers continue polling and atomically claiming eligible jobs from PostgreSQL when it is disabled. Redis is an optional cache/rate-limit adapter with local fallback behavior.

## Docker stack

```powershell
docker compose up --build -d
docker compose logs -f taskforge
docker compose down
```

The compose stack includes PostgreSQL 16, RabbitMQ with its management plugin, Redis 7, Prometheus, and Grafana. Development-only service credentials are in `docker-compose.yml`; change them before using this stack outside a trusted local environment.

## HTTP endpoints

```powershell
curl.exe http://localhost:8080/actuator/health
curl.exe http://localhost:8080/swagger-ui.html
curl.exe http://localhost:8080/api/v1/metrics/summary

curl.exe -X POST http://localhost:8080/api/v1/jobs `
  -H "Content-Type: application/json" `
  -H "Idempotency-Key: report-2026-001" `
  -d '{\"jobType\":\"REPORT_GENERATION\",\"payload\":{\"report\":\"monthly\"},\"priority\":5,\"maxAttempts\":3}'

curl.exe "http://localhost:8080/api/v1/jobs?status=COMPLETED&page=0&size=20"
curl.exe -X POST http://localhost:8080/api/v1/jobs/{job-id}/cancel
curl.exe -X POST http://localhost:8080/api/v1/jobs/{job-id}/replay
```

`POST /api/v1/jobs/batch` accepts up to 1,000 job objects. Each request can use an `Idempotency-Key` header or `idempotencyKey` body property. Priority is 1–10; `scheduledAt` is an ISO-8601 instant; `maxAttempts` is 1–20. A `FAILING_TEST_JOB` intentionally fails its configured number of attempts to exercise retry and DLQ transitions.

## Monitoring and load testing

- Dashboard: `http://localhost:8080/`
- OpenAPI UI: `http://localhost:8080/swagger-ui.html`
- Health: `http://localhost:8080/actuator/health`
- Prometheus metrics: `http://localhost:8080/actuator/prometheus`
- Prometheus UI (Docker): `http://localhost:9090/`
- Grafana (Docker): `http://localhost:3000/` (development login: `admin` / `taskforge`)
- RabbitMQ management (Docker): `http://localhost:15672/` (development login: `taskforge` / `taskforge`)

Run the 200-concurrent-submission k6 scenario with:

```powershell
k6 run .\load-tests\k6-script.js
```

## Reliability behavior

- A unique database constraint enforces idempotency; Redis is an optional lookup cache.
- Workers claim eligible jobs using a conditional atomic database update.
- Failed jobs retry with exponential delay and bounded jitter. Jobs at `maxAttempts` transition to `DEAD_LETTER` and emit a DLQ outbox event.
- The scheduled recovery sweeper re-queues jobs whose worker heartbeat expired.
- Job creation and its dispatch outbox event are committed in the same transaction. The outbox publisher provides at-least-once RabbitMQ delivery; consumers must tolerate duplicate signals.

## Validation

```powershell
.\mvnw.cmd clean test
```

The suite includes retry-policy unit tests and HTTP integration coverage for dashboard/health, job completion, idempotency, concurrent duplicate submissions, cancellation, retry-to-DLQ, and replay.
