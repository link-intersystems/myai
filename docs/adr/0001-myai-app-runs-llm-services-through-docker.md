---
status: accepted
---

# The myai app runs managed LLM services as Docker containers it creates itself

Today each LLM service (`ollama-gpu`, `ollama-cpu`, Strata) and the router are separate services in a hand-maintained Compose stack, and the myai app can only start, stop and restart containers that Compose already created. We decided that the myai app becomes the single deployment unit: one Docker container that contains the router and that creates, starts, restarts, stops and removes the containers of managed LLM services through the Docker API, reached over the Docker socket file or a TCP socket. The container settings (image, devices, environment, volumes, ports) are derived from the LLM service's settings and device assignment by its LLM service type's plugin, which only returns a declarative container spec; the core alone talks to Docker, so the private network, ownership labels and device conflicts are enforced the same way for every type. We chose this because adding or reconfiguring an LLM service should be done in the web UI, not by editing Compose files and `.env`, and because the set of LLM service types is meant to be extended by plugins, which a static Compose file cannot follow.

The myai app container itself is still started from a Compose file, even though it is the only service in it, so that it has a reproducible deployment. That Compose file also creates a dedicated network to which only the myai app and the managed LLM service containers are attached; the app attaches every LLM service container it creates to it. Other services such as nginx, Open WebUI and SearXNG are not managed by the myai app and stay outside this decision.

## Considered Options

- **Keep Compose and let the app only start/stop existing containers** (today): every new LLM service or device layout needs a Compose edit and a redeploy, and settings reach the containers through files read by entrypoint wrappers.
- **Generate a Compose file and run `docker compose`**: needs the Compose CLI inside the app's image and still splits the truth between the app's settings and a generated file.

## Consequences

- The app needs Docker API rights to create and remove containers with device access, which is effectively root on the host. The current `docker-proxy` allow-list (inspect, logs, start, stop and restart of named containers) is not enough and must be widened deliberately, or the app must be trusted with the socket.
- The app owns the lifecycle of the containers it created, so it must recognise them again after its own restart (for example by labels) and not touch containers it did not create.
- The separate router service and its image go away; the router is part of the myai app.
- Managed LLM services are not published and have no direct access path; clients reach them only through the router endpoint of the myai app. Today's direct paths such as nginx's `/ollama/` go away.
