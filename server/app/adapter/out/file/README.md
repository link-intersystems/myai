# myai-adapter-out-file

JSON file storage in `myai.data-dir`: LLM services in `llm-services.json` (`LlmServiceRepositoryPort`), their secrets separately in `secrets/llm-service-secrets.json` (`SecretStorePort`), file `rw-------` in a `rwx------` directory. The services last started on their page in `running-services.json` (`LlmServiceRunStatePort`), whether they run with myai in `service-binding.json` (`LlmServiceBindingSettingsPort`). Files are replaced atomically.
