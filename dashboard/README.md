# Ollama dashboard

Spring Boot 3.5.16 · Spring MVC · Thymeleaf · Java 17+ (including Java 25) · Gradle 8.14+ · Gradle Kotlin DSL (application in Java).

## Run

```bash
gradle bootRun
```

Open http://localhost:8080. By default, the app queries http://localhost:11434/api/ps.
For your reverse proxy:

```bash
OLLAMA_URL=https://ai.fritz.box/ollama gradle bootRun
```

## Configure multiple servers

Create `application.yml` next to the project (or next to the executable JAR):

```yaml
server:
  port: 8080
dashboard:
  refresh-seconds: 5
  timeout-seconds: 3
  servers:
    - name: Local AI
      url: https://ai.fritz.box/ollama
    - name: Second server
      url: http://192.168.178.118:11434
```

Restart to apply configuration changes. All configured servers are queried concurrently.
URLs are Ollama base URLs, without `/api/ps`; reverse-proxy path prefixes are supported.
Requests originate on the Spring Boot server, so browser CORS access to Ollama is unnecessary.
A failed server gets its own error card while other servers remain visible. Refresh requests
never overlap in a browser tab; the next refresh runs five seconds after the previous one completes.
If the dashboard refresh itself fails, previous results remain visible with a stale-results warning.

## Build and test

```bash
gradle clean test bootJar
java -jar build/libs/ollama-dashboard-1.0.0.jar
```

## Data and access

`GET /api/ps` reports only currently loaded models, not downloaded models.
Memory and GPU share use Ollama's reported `size` and `size_vram`; GPU share is
`size_vram / size`, not GPU utilization. VRAM is aggregate, not per GPU. Context length
is shown when supplied by Ollama. Expiry timestamps use your browser's local timezone.
The dashboard is read-only: it does not load or unload models.
There is no dashboard authentication; use your trusted LAN or an authenticated reverse proxy.

Sources: https://docs.ollama.com/api/ps and https://docs.spring.io/spring-boot/3.5/system-requirements.html
