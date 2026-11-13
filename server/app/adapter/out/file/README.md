# myai-adapter-out-file

JSON file storage in `myai.data-dir`: LLM services in `llm-services.json` (`LlmServiceRepositoryPort`), their secrets separately in `secrets/llm-service-secrets.json` (`SecretStorePort`), file `rw-------` in a `rwx------` directory. Files are replaced atomically.
