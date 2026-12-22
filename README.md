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

### With the Docker image (recommended)

Releases are published on Docker Hub as [`linkintersystems/myai-app`](https://hub.docker.com/r/linkintersystems/myai-app), tagged `<major>.<minor>.<service>`, `<major>.<minor>` and `latest`. myai creates the service containers through the Docker API, which it reaches through a socket proxy that passes only the calls it needs, and attaches them to the network `myai-llm`.

`compose.yaml`:

```yaml
name: myai

services:
  myai:
    image: linkintersystems/myai-app:latest
    container_name: myai
    restart: unless-stopped
    # myai stops the services when it stops.
    stop_grace_period: 3m
    environment:
      MYAI_DOCKER_HOST: tcp://docker-proxy:2375
      MYAI_DOCKER_NETWORK: myai-llm
      # Group ids that may use the GPU device nodes: getent group render video
      MYAI_DOCKER_DEVICE_GROUPS: "992,44"
      MYAI_DEVICES_AMDGPU_IDS: /host/usr/share/libdrm/amdgpu.ids
      MYAI_DEVICES_PCI_IDS: /host/usr/share/misc/pci.ids
      # The name of the server certificate myai generates (or set MYAI_TLS_CERTIFICATE and
      # MYAI_TLS_PRIVATE_KEY to PEM files of your own).
      MYAI_TLS_COMMON_NAME: ai.fritz.box
    ports:
      - "8443:8443"
    volumes:
      - myai-data:/data
      - ./myai-plugins:/plugins
      # The host's GPU name databases (packages pci.ids, libdrm-common).
      - /usr/share:/host/usr/share:ro
    networks:
      - default
      - docker-control
      - llm
    security_opt:
      - no-new-privileges:true

  # Passes only the Docker API calls myai needs.
  docker-proxy:
    image: wollomatic/socket-proxy:1.13.1
    restart: unless-stopped
    # Reads the Docker socket as the host's docker group: getent group docker
    user: "65534:999"
    read_only: true
    mem_limit: 64M
    cap_drop:
      - ALL
    security_opt:
      - no-new-privileges:true
    command:
      - -listenip=0.0.0.0
      - -allowfrom=0.0.0.0/0
      - -allowGET=(/v1\.[0-9]+)?/(_ping|containers/json|containers/[a-zA-Z0-9_.-]+/(json|logs|archive)|exec/[a-zA-Z0-9]+/json|images/[^?]+/json)
      - -allowHEAD=(/v1\.[0-9]+)?/_ping
      - -allowPOST=(/v1\.[0-9]+)?/(containers/create|containers/[a-zA-Z0-9_.-]+/(start|stop|restart|exec)|exec/[a-zA-Z0-9]+/start|images/create|build)
      - -allowDELETE=(/v1\.[0-9]+)?/containers/[a-zA-Z0-9_.-]+
    volumes:
      - /var/run/docker.sock:/var/run/docker.sock:ro
    networks:
      - docker-control

networks:
  # Only myai and the socket proxy; no route outside.
  docker-control:
    internal: true
  # myai and the service containers (a fixed name: myai attaches them by name).
  llm:
    name: myai-llm

volumes:
  myai-data:
```

Check the group ids in `MYAI_DOCKER_DEVICE_GROUPS` and `user` against `getent group render video docker`, then:

```bash
docker compose up -d
docker exec myai get-pass    # the initial password of the user admin
```

Open `https://<host>:8443` and log in as `admin`. Without a certificate of your own, myai generates a self-signed one for `MYAI_TLS_COMMON_NAME`; `docker exec myai cat /data/secrets/tls/server.crt` prints it, for clients to trust. myai deletes the initial password file once you change the password.

Port 8080 serves plain HTTP for the service containers on `myai-llm` and needs no host port. [`server/compose.yaml`](server/compose.yaml) shows a stack with nginx in front instead.

### From the repository

To build the image yourself or set up a whole server, with Ansible from `server/ansible/` (see its [README](server/ansible/README.md)):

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
