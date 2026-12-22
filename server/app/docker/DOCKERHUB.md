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

myai needs a Docker API to create the service containers, and a Docker network that they share. Pass the Docker API through a socket proxy, so myai can only make the calls it needs (see the project's `server/compose.yaml` for the full allow-list).

```bash
docker network create myai-llm
```

`compose.yaml`:

```yaml
services:
  myai:
    image: linkintersystems/myai-app:latest
    container_name: myai
    restart: unless-stopped
    stop_grace_period: 3m
    environment:
      MYAI_DOCKER_HOST: tcp://docker-proxy:2375
      MYAI_DOCKER_NETWORK: myai-llm
      # Group ids that may use the GPU device nodes: getent group render video
      MYAI_DOCKER_DEVICE_GROUPS: "992,44"
      MYAI_DEVICES_AMDGPU_IDS: /host/usr/share/libdrm/amdgpu.ids
      MYAI_DEVICES_PCI_IDS: /host/usr/share/misc/pci.ids
    ports:
      - "8080:8080"
    volumes:
      - myai-data:/data
      - ./myai-plugins:/plugins
      - /usr/share:/host/usr/share:ro
    networks: [default, llm]

  docker-proxy:
    image: wollomatic/socket-proxy:1.13.1
    restart: unless-stopped
    volumes:
      - /var/run/docker.sock:/var/run/docker.sock:ro
    # Allow-list: copy the command of docker-proxy from the project's server/compose.yaml.

volumes:
  myai-data:

networks:
  llm:
    name: myai-llm
    external: true
```

```bash
docker compose up -d
docker exec myai get-pass    # the initial password of the user admin
```

Open `http://<host>:8080` and log in as `admin`. myai deletes the initial password file once you change the password.

In production, put a TLS-terminating reverse proxy in front of port 8080. The project's `server/compose.yaml` shows the complete stack with nginx.

## Configuration

| Environment variable | Default | Meaning |
|---|---|---|
| `MYAI_DOCKER_HOST` | `unix:///var/run/docker.sock` | The Docker API that myai creates the service containers through. |
| `MYAI_DOCKER_NETWORK` | `myai-llm` | The Docker network of the services. It must exist. |
| `MYAI_DOCKER_DEVICE_GROUPS` | | Group ids added to every service container that gets GPUs (`render`, `video`). |
| `MYAI_SAFE_START` | `false` | `true`: do not start the services that ran before myai stopped. Use it when a service breaks myai or the host on startup. |
| `MYAI_DEVICES_AMDGPU_IDS` | `/usr/share/libdrm/amdgpu.ids` | The GPU name database for AMD GPUs. |
| `MYAI_DEVICES_PCI_IDS` | `/usr/share/misc/pci.ids` | The PCI name database. |

## Volumes

| Path | Content |
|---|---|
| `/data` | Services, routing strategies, users and, owner-only, their secrets. Back it up. |
| `/plugins` | The plugin directory. On first start it gets the bundled plugins and a `.automatic-update` file listing them, so they update with the image. Delete a plugin's JAR to remove it, and edit or delete `.automatic-update` to stop updates. |

## Ports

| Port | Use |
|---|---|
| `8080` | Web UI and router (`/router/`). |

## Tags

| Tag | Image |
|---|---|
| `<major>.<minor>.<service>`, e.g. `1.0.1` | One release. |
| `<major>.<minor>`, e.g. `1.0` | The latest service release of that minor version. |
| `latest` | The latest release. |

Each release is built from the Git tag `v<version>` of the repository.

## License

Apache License 2.0, Copyright Link Intersystems. The image contains `LICENSE` and `NOTICE` in `/app`.
