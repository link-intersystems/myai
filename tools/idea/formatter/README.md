# IntelliJ IDEA formatter in Docker

Build from this directory:

```sh
docker build -t idea-formatter .
```

Run from the project root (Linux/macOS shell):

```sh
docker run --rm --user "$(id -u):$(id -g)" \
  --mount "type=bind,source=$(pwd),target=/project" \
  idea-formatter
```

This edits the mounted files in place, recursively. It explicitly loads
`.idea/codeStyles/Project.xml` when present and otherwise allows IDEA defaults.
IDEA also applies applicable `.editorconfig` settings. Only file types supported
by the bundled plugins can be formatted; unsupported files are not converted.
Recursive traversal is not a Git-aware file selection mechanism. For repositories
with dependencies or generated output, pass your source directories explicitly.

Limit to Java and Kotlin in `src`, using project settings:

```sh
docker run --rm --user "$(id -u):$(id -g)" \
  --mount "type=bind,source=$(pwd),target=/project" \
  idea-formatter -r -s /project/.idea/codeStyles/Project.xml \
  -m '*.java,*.kt,*.kts' /project/src
```

An exported code-style XML can also be mounted and supplied with `-s`.
Arguments override the automatic invocation, so include settings or
`-allowDefaults` as appropriate. See the formatter's options with:

```sh
docker run --rm idea-formatter -h
```

The default is Community Edition 2025.2.4, a deliberately pinned release rather
than the latest version. Change it to match your IDE using:

```sh
docker build --build-arg IDEA_VERSION=2025.2.4 -t idea-formatter .
```

The download naming in this Dockerfile targets Community Edition releases;
newer unified IDEA distributions may require a different download URL.
The image includes IDEA's bundled runtime, so a separate JDK is unnecessary.
Downloads are verified against JetBrains' published SHA-256 checksum.

Reference: https://www.jetbrains.com/help/idea/command-line-formatter.html

Validation: shell syntax and wrapper argument handling checked locally.
The Docker image has not been built or run in this environment.
