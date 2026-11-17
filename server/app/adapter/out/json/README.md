# myai-adapter-out-json

`BackupCodecPort` with Jackson: writes and reads a backup as one indented JSON document (`"format": "myai-backup"`, `"version": 1`, `services`, `secrets` by service id, `routing` with `active` and `strategies`, `users` with name, role, status and, with secrets, `passwordHash` and `apiTokenHash`, and the optional `inactiveExternalServices` and `profiles` with `id`, `name`, `services` and `routingStrategy`); another format or version, or a value the domain rejects, is `UnreadableBackupException`.

`InferenceJsonPort` with Jackson: reads the model and the latest user text of Anthropic and OpenAI requests, replaces the model, and writes OpenAI model lists and errors in the client's API format.
