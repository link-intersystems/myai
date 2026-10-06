# Build context is the repo root (../..), since this is a Gradle multi-module
# project and needs the wrapper + settings.gradle.kts alongside dashboard/.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY gradlew build.gradle.kts settings.gradle.kts ./
COPY gradle ./gradle
COPY dashboard ./dashboard
RUN chmod +x gradlew && ./gradlew :dashboard:bootJar --no-daemon

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=build /workspace/dashboard/build/libs/dashboard-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
