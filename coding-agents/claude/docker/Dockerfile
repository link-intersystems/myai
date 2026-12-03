# Claude Code in a plain Docker container, an alternative to the sbx sandbox.
# Build: docker build --build-arg UID=$(id -u) --build-arg GID=$(id -g) -t myai/claude coding-agents/claude/docker
FROM eclipse-temurin:25-jdk-noble

ARG UID=1000
ARG GID=1000

RUN apt-get update \
 && apt-get install -y --no-install-recommends \
      bash ca-certificates curl git gnupg less openssh-client procps ripgrep sudo unzip \
 && rm -rf /var/lib/apt/lists/*

# Non-root user: Claude refuses --dangerously-skip-permissions as root.
# The UID/GID match the host user so files in the mounted project keep their owner.
RUN (getent passwd "$UID" | cut -d: -f1 | xargs -r userdel -r) \
 && (getent group "$GID" >/dev/null || groupadd -g "$GID" agent) \
 && useradd -m -u "$UID" -g "$GID" -s /bin/bash agent \
 && echo 'agent ALL=(ALL) NOPASSWD:ALL' >/etc/sudoers.d/agent

USER agent
ENV PATH="/home/agent/.local/bin:${PATH}"
RUN curl -fsSL https://claude.ai/install.sh | bash \
 && claude --version

WORKDIR /workspace
ENTRYPOINT ["claude", "--dangerously-skip-permissions"]
