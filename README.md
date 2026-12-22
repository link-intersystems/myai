# myai

[![Docker Hub](https://img.shields.io/docker/v/linkintersystems/myai-app?sort=semver&label=Docker%20Hub)](https://hub.docker.com/r/linkintersystems/myai-app)

A self-hosted platform for local AI inference and coding agents. One web app runs your model servers as Docker containers, assigns GPUs to them and routes Anthropic- and OpenAI-compatible requests to them, so coding agents such as Claude Code and OpenCode can work against local models.

```
 clients, coding agents ──► nginx (TLS) ──► myai app ──► service containers on the network myai-llm
                                             │  /           web UI: services, devices, profiles, routing, users
                                             │  /router/    Anthropic + OpenAI API, routed and translated
                                             └─ Docker API (through a socket proxy)
```

## Features

- **Services:** add, configure, start and stop model servers (Ollama, Strata, Open WebUI, SearXNG, SearXNG MCP, any other image, or external OpenAI-compatible APIs). myai creates their containers and passes them the GPUs you assign.
- **Devices:** the host's GPUs with VRAM use and load, and which service uses which device.
- **Profiles:** switch to a named selection of services and a routing strategy as a whole, for example one large model across all GPUs, or one model per GPU.
- **Model manager:** list, install and remove the models of a service, while it runs or while it is stopped.
- **Router:** one endpoint (`/router/v1/messages`, `/router/v1/chat/completions`, `/router/v1/models`). Routing strategies choose the service by model or by payload, and requests are translated between the Anthropic and OpenAI APIs, streaming and tool calls included.
- **Users:** login for every page, admins, per-user API tokens for the router, optional self-registration.
- **Plugins:** every service type, routing strategy and agent support is a plugin JAR. The bundled plugins update with the image.
- **Operations:** container logs and files, image update checks, backup and restore.

## Repository layout

| Path | Content |
|---|---|
| [`server/`](server/README.md) | The server stack: `compose.yaml` (myai app, Docker socket proxy, nginx), nginx config, `configure.sh` for TLS |
| [`server/app/`](server/app/README.md) | The myai app: Spring Boot, hexagonal modules, bundled plugins in `plugins/` |
| [`server/ansible/`](server/ansible/README.md) | Turns a plain Ubuntu server into a running myai stack, started at boot |
| [`server/mcp/`](server/mcp) | The SearXNG MCP server, bundled as the image of the SearXNG MCP service |
| [`coding-agents/`](coding-agents) | `sbx-claude` and `sbx-opencode`: run Claude Code or OpenCode in a Docker sandbox per project, against a myai server or natively (bash and PowerShell) |
| [`tools/`](tools) | A Dockerized IntelliJ IDEA formatter |
| [`scripts/`](scripts) | `release.sh` (releases a version), `check-gpus.sh` (GPU diagnostics on the server) |
| [`docs/adr/`](docs/adr) | Architecture decisions |
| [`GLOSSARY.md`](GLOSSARY.md) | Domain vocabulary |

## Getting started

### On a server

With Ansible, from `server/ansible/` (see its [README](server/ansible/README.md)):

```bash
cp inventory.example.yml inventory.yml     # set the server's address and user
ansible-playbook site.yml -K
```

Or by hand, on a Linux host with Docker (see [`server/README.md`](server/README.md) for the prerequisites):

```bash
cd server
./configure.sh                    # DNS name and TLS certificate for nginx
docker compose up -d --build
docker exec myai get-pass         # the initial password of the user admin
```

Then open `https://<server>/` and log in as `admin`.

### Docker image

Releases are published on Docker Hub as [`linkintersystems/myai-app`](https://hub.docker.com/r/linkintersystems/myai-app), tagged `<major>.<minor>.<service>`, `<major>.<minor>` and `latest`:

```bash
docker pull linkintersystems/myai-app:latest
```

The image overview ([`server/app/docker/DOCKERHUB.md`](server/app/docker/DOCKERHUB.md)) shows a minimal Compose setup.

### Coding agents

```bash
coding-agents/claude/sandbox/sbx-claude run      # Claude Code in this directory's sandbox
coding-agents/opencode/sandbox/sbx-opencode run  # OpenCode, the same way
```

Per-server settings (base URL, model, API token) live in `~/.myai/host.conf`; see [`coding-agents/claude/sandbox/README.md`](coding-agents/claude/sandbox/README.md).

## Development

The app needs Java 25 (the Gradle toolchain) and Docker for the integration tests. From `server/app/`:

```bash
./gradlew build                  # compile and test everything
./gradlew :myai-boot:bootRun     # http://localhost:8080, data in boot/build/run
```

Each module's `README.md` describes it, and [`server/app/README.md`](server/app/README.md) lists the configuration properties and pages. Plugins depend only on [`plugin-api`](server/app/plugin-api/README.md).

### Releasing

Versions are Maven style: `myaiVersion` in `server/app/gradle.properties` is `<major>.<minor>.<service>-SNAPSHOT` between releases.

```bash
scripts/release.sh -n    # show what would be released
scripts/release.sh       # commit the release, tag v<version>, commit the next -SNAPSHOT, ask to push
```

Every push runs the tests. A pushed tag `v<version>` also builds the image and pushes it to Docker Hub ([`.github/workflows/myai-image.yml`](.github/workflows/myai-image.yml)).

## License

[Apache License 2.0](LICENSE), Copyright Link Intersystems. See [`NOTICE`](NOTICE).
