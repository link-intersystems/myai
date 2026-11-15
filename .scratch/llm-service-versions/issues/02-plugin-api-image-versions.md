# What does an LLM service type tell the core about its image versions?

Type: grilling
Status: resolved
Blocked by: 01
Parent: [LLM service image versions](../map.md)

## Question

What is the plugin-api contract by which an LLM service type decides the following, while the core fetches the tags (ADR 0002)?

- the variant of an image tag, e.g. `-rocm` vs plain;
- the order of versions within a variant;
- whether a tag is floating, e.g. `latest`;
- which image the service is currently set to.

## Answer

- A new **optional** plugin-api interface `ImageVersioning` that a `ManagedLlmServiceType` may also implement. It is backward compatible: `myaiPluginApiVersion` / `MyaiPlugin.API_VERSION` go from 1.3 to 1.4. Without the interface, the dialog lists all tags and the service is never updateable.
- **Current image**: the core reads `containerSpec(config).image()`; there is no new method.
- **Applying a pick**: `Settings withImage(Settings settings, String image)`, implemented by the plugin with its own settings key. No reserved key in plugin-api.
- **Classification**: `Optional<ImageTag> imageTag(String tag)` returns one of:
  - a versioned tag (variant, possibly empty, plus a version that can be ordered);
  - a floating tag;
  - empty, for an unknown tag. Unknown tags are ignored for updateable, and shown only with "show all tags".
- **Default implementation** in the interface: the leading dotted numbers are the version, the rest after `-` is the variant, and `latest`/`main` are floating. Ollama, Strata, Open WebUI and SearXNG implement only `withImage`.
- **Candidates** come only from the repository of the current image.
- **A service on a floating tag**: with "show all tags" off, its dialog lists all versioned tags plus the floating ones, so the admin can pin a version. It is updateable only through a digest change.
