# The myai app with its bundled plugins. Build context: server/app, plus server/mcp as the
# additional context "mcp" (the searxng-mcp plugin bundles it as its image's build context) and the
# repository root as "repository" (only its LICENSE and NOTICE are used).
FROM eclipse-temurin:25-jdk AS build
# The version of the jar (myaiVersion); empty: the one in gradle.properties.
ARG MYAI_VERSION
WORKDIR /workspace
COPY . .
COPY --from=mcp . /mcp
# Gradle and the dependencies are kept in a build cache, so they are downloaded only once.
RUN --mount=type=cache,target=/root/.gradle chmod +x gradlew \
    && ./gradlew --no-daemon ${MYAI_VERSION:+-PmyaiVersion=$MYAI_VERSION} :myai-boot:bootJar :myai-boot:collectBundledPlugins -x test

# Debian-based JRE (not Alpine): docker-java's Unix socket support needs glibc.
FROM eclipse-temurin:25-jre
LABEL org.opencontainers.image.licenses="Apache-2.0"
WORKDIR /app
COPY --from=repository LICENSE NOTICE /app/
COPY --from=build /workspace/boot/build/libs/myai-boot.jar app.jar
COPY --from=build /workspace/boot/build/bundled-plugins/ bundled-plugins/
# docker exec myai get-pass prints the admin's initial password.
COPY --chmod=755 docker/get-pass /usr/local/bin/get-pass
ENV MYAI_PLUGINS_BUNDLED_DIRECTORY=/app/bundled-plugins \
    MYAI_PLUGINS_DIRECTORY=/plugins \
    MYAI_DATA_DIR=/data
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
