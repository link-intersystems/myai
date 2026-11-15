# 06 plugin-api 1.4: ImageVersioning

Status: ready-for-agent
Blocked by:

Spec: [../spec.md](../spec.md), "plugin-api 1.4"

## What

Add the optional interface `ImageVersioning` (`withImage`, `imageTag` with the default classification) and `ImageTag` to `plugin-api`, raise `myaiPluginApiVersion` / `MyaiPlugin.API_VERSION` to 1.4, and implement `withImage` in the Ollama, Strata, Open WebUI and SearXNG plugins.

## Acceptance criteria

- [x] `ImageTag` is a versioned tag (variant, orderable version), a floating tag or absent for an unknown tag.
- [x] The default `imageTag` reads leading dotted numbers as the version and the rest after `-` as the variant; `latest` and `main` are floating; unit tests cover `0.12.3-rocm`, `0.12.3`, `0.13.0-rc1-rocm`, `latest`, `nightly-build`.
- [x] Plugins built against 1.3 still load.
- [x] The four plugins return settings with the image replaced, using their own settings key.

## Comments

Implemented: `ImageVersioning`, `ImageTag` (`Versioned`/`Floating`), `ImageVersion` (ordered number by number; a longer version with the same prefix is newer, so 1.2.0 > 1.2), `ImageTagClassifier` (default; numbers up to 18 digits) in plugin-api 1.4; `withImage` in Ollama, Strata, Open WebUI, SearXNG with a component test each; plugin-api README. `./gradlew build` passes. Loading 1.3 plugins is covered by the existing `PluginApiVersion` rule. Noticed: `RouterClientsComponentTest.acceptsOnlyTheUnforgedTokenOfAnExistingService` fails when the random token already ends in `0` (1 in 16).
