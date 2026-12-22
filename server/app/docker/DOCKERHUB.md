# myai

A self-hosted control center for local AI inference. myai runs your model servers (Ollama, Strata, Open WebUI, SearXNG and any other image) as Docker containers, assigns GPUs to them, and routes Anthropic- and OpenAI-compatible requests to them through one endpoint.

Source, documentation and issues: [github.com/link-intersystems/myai](https://github.com/link-intersystems/myai)

## Features

- **Services:** add, configure, start and stop model servers from the web UI. myai creates their containers and passes them the GPUs you assign.
- **Devices:** see the host's GPUs with their VRAM use and load, and which service uses which GPU.
- **Profiles:** switch to a named selection of services and a routing strategy as a whole, for example one large model across all GPUs or one model per GPU.
- **Model manager:** list, install and remove the models of a service, while it runs or while it is stopped.
- **Router:** one endpoint for Anthropic- and OpenAI-compatible clients (`/router/v1/messages`, `/router/v1/chat/completions`, `/router/v1/models`). Routing strategies choose the service by model or payload, and requests are translated between the two APIs. API tokens per user.
- **Users:** login for every page, admins, API tokens, optional self-registration.
- **Plugins:** every service type and routing strategy is a plugin. The bundled plugins update with the image, and you can add your own.
- **Update check:** shows when a newer image of a service is available.
- **Backup:** export and import services, routing strategies and users.

## Quick start

myai creates the service containers through the Docker API, which it reaches through a socket proxy that passes only the calls it needs, and attaches them to the network `myai-llm`.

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

Port 8080 serves plain HTTP for the service containers on `myai-llm` (the router URL they get); it needs no host port. The project's [`server/compose.yaml`](https://github.com/link-intersystems/myai/blob/main/server/compose.yaml) runs it on 443 with port 80 redirecting there (`MYAI_TLS_REDIRECT_PORT`, `MYAI_TLS_REDIRECT_HTTPS_PORT`).

## Configuration

| Environment variable | Default | Meaning |
|---|---|---|
| `MYAI_DOCKER_HOST` | `unix:///var/run/docker.sock` | The Docker API that myai creates the service containers through. |
| `MYAI_DOCKER_NETWORK` | `myai-llm` | The Docker network of the services. It must exist. |
| `MYAI_DOCKER_DEVICE_GROUPS` | | Group ids added to every service container that gets GPUs (`render`, `video`). |
| `MYAI_SAFE_START` | `false` | `true`: do not start the services that ran before myai stopped. Use it when a service breaks myai or the host on startup. |
| `MYAI_DEVICES_AMDGPU_IDS` | `/usr/share/libdrm/amdgpu.ids` | The GPU name database for AMD GPUs. |
| `MYAI_DEVICES_PCI_IDS` | `/usr/share/misc/pci.ids` | The PCI name database. |
| `MYAI_TLS_ENABLED` | `true` | Serve HTTPS on `MYAI_TLS_PORT`. HTTP on 8080 stays, for the services. |
| `MYAI_TLS_PORT` | `8443` | The HTTPS port. |
| `MYAI_TLS_CERTIFICATE`, `MYAI_TLS_PRIVATE_KEY` | | PEM files of your own server certificate and its key (both or neither). |
| `MYAI_TLS_COMMON_NAME` | `ai.fritz.box` | Without your own certificate: the name myai generates a self-signed certificate for, in `/data/secrets/tls/` (825 days, renewed 30 days before it expires or when the names change). |
| `MYAI_TLS_REDIRECT_PORT`, `MYAI_TLS_REDIRECT_HTTPS_PORT` | | A plain HTTP port that redirects every request to HTTPS on the given port (default `MYAI_TLS_PORT`), e.g. 8081 published as 80, and 443. |
| `MYAI_TLS_ALTERNATIVE_NAMES` | | More DNS names or IP addresses of the generated certificate, comma separated. |

## Volumes

| Path | Content |
|---|---|
| `/data` | Services, routing strategies, users and, owner-only, their secrets. Back it up. |
| `/plugins` | The plugin directory. On first start it gets the bundled plugins and a `.automatic-update` file listing them, so they update with the image. Delete a plugin's JAR to remove it, and edit or delete `.automatic-update` to stop updates. |

## Ports

| Port | Use |
|---|---|
| `8443` | Web UI and router (`/router/`) over HTTPS. |
| `8080` | The same over plain HTTP, for the service containers on `myai-llm`. |

## Tags

| Tag | Image |
|---|---|
| `<major>.<minor>.<service>`, e.g. `1.0.1` | One release. |
| `<major>.<minor>`, e.g. `1.0` | The latest service release of that minor version. |
| `latest` | The latest release. |

Each release is built from the Git tag `v<version>` of the repository.

## License

Apache License 2.0, Copyright Link Intersystems. The image contains `LICENSE` and `NOTICE` in `/app`.
