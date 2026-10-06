ARG OLLAMA_IMAGE=ollama/ollama:rocm
FROM ${OLLAMA_IMAGE}
ENV OLLAMA_HOST=0.0.0.0:11434 \
    OLLAMA_MODELS=/root/.ollama/models
COPY models.txt /etc/ollama/models.txt
COPY entrypoint.sh /usr/local/bin/ollama-start
RUN chmod +x /usr/local/bin/ollama-start
EXPOSE 11434
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
  CMD test -f /tmp/ollama-ready && OLLAMA_HOST=127.0.0.1:11434 ollama list >/dev/null 2>&1
ENTRYPOINT ["/usr/local/bin/ollama-start"]
