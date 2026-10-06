FROM ubuntu:24.04

# Match this to your team's IDE version for consistent formatting.
ARG IDEA_VERSION=2025.2.4
ARG TARGETARCH

RUN apt-get update && apt-get install -y --no-install-recommends \
    ca-certificates curl fontconfig fonts-dejavu-core \
    libfreetype6 libxext6 libxi6 libxrender1 libxtst6 \
    libglib2.0-0t64 libgtk-3-0t64 libnss3 libasound2t64 \
    && rm -rf /var/lib/apt/lists/*

RUN set -eu; \
    case "$TARGETARCH" in \
      amd64) suffix='' ;; \
      arm64) suffix='-aarch64' ;; \
      *) echo "Unsupported architecture: $TARGETARCH" >&2; exit 1 ;; \
    esac; \
    archive="ideaIC-${IDEA_VERSION}${suffix}.tar.gz"; \
    url="https://download.jetbrains.com/idea/${archive}"; \
    curl -fsSL --retry 3 "$url" -o /tmp/idea.tar.gz; \
    curl -fsSL --retry 3 "${url}.sha256" -o /tmp/idea.sha256; \
    checksum="$(awk 'NR == 1 {print $1}' /tmp/idea.sha256)"; \
    printf '%s  /tmp/idea.tar.gz\n' "$checksum" | sha256sum -c -; \
    mkdir -p /opt/idea; \
    tar -xzf /tmp/idea.tar.gz -C /opt/idea --strip-components=1; \
    rm /tmp/idea.tar.gz /tmp/idea.sha256

COPY --chmod=755 format-project.sh /usr/local/bin/format-project
WORKDIR /project
ENTRYPOINT ["/usr/local/bin/format-project"]
