# Ollama with automatic model initialization

AMD ROCm setup for your dual R9700 server. Extract all files into one directory.

Start from that directory:

```bash
docker compose up -d --build
docker compose logs -f ollama
```

The old Ollama container must first be removed if it also uses the name `ollama`.
The host Ollama service must be stopped if it uses port 11434.
This Compose file reuses `/ai/models/ollama`; removing the container preserves it.

Edit `models.txt`: registry names occupy one line each. Custom variants use
`TARGET BASE CONTEXT_SIZE`. Comments and blank lines are allowed.
Existing models are reused, not updated or deleted. Missing models are pulled.
Custom variants are recreated at every startup to apply the configured context.
After changing the list, run `docker compose restart ollama`.
For updated startup code, run `docker compose up -d --build`.

The supplied list keeps the base models and custom 128k/64k variants from our
selection. `tev1:4b` is omitted from automatic downloads because its registry
availability has not been verified. If it exists in the mounted model store it
remains available; add it to the list if it can be pulled from your registry.
Other local custom models require their own base/context line or Modelfile.

Readiness is reported by Docker health only after model initialization finishes.
The API starts earlier, so wait for the container to become healthy before using
it. Download/create failures exit the container; the restart policy retries.
A 128k context sets the runtime default and consumes additional KV-cache memory;
it does not retrain the model or guarantee GPU fit.

The API is published on host loopback for NGINX and your host-network Open WebUI.
Inside this Docker network other services can use `http://ollama:11434`.
To use another Ollama version, set the Docker build argument `OLLAMA_IMAGE` to a
specific official ROCm image tag.
