# myai app

The one pluggable myai app (see `GLOSSARY.md`, `docs/adr/` and `.scratch/myai-app-refactoring/spec.md` at the repo root). It replaces `server/myai-app/` and `server/router/` at the cut-over.

Hexagonal layout per `.sandbox/config/claude/ARCHITECTURE.md`; Gradle project names are `myai-<path joined with ->`. Shared build conventions live in `build-logic/`.

```bash
./gradlew build                      # compile and test everything
./gradlew :myai-boot:bootRun         # run locally on http://localhost:8080
```
