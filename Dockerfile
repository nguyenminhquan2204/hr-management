# syntax=docker/dockerfile:1

############################################
# Stage 1: BUILD (needs JDK + Maven)
############################################
# The project uses Java 25 (pom.xml: java.version=25)
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Copy the Maven wrapper and pom.xml BEFORE the source code.
# Docker caches per layer: when only Java code changes, the dependency
# download layer below is reused, so builds are much faster.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw

# Download dependencies first. The cache mount keeps ~/.m2 between builds.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline

# Copy the source, then build the jar. Tests are skipped because they need a real database.
# (Run tests in CI, not while building the image.)
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q clean package -DskipTests

# Split the jar into layers (dependencies / application) the Spring Boot way.
# Dependencies rarely change, so that layer is cached and later deploys only push the (small) code layer.
RUN java -Djarmode=tools -jar target/*.jar extract --layers --destination /workspace/extracted

############################################
# Stage 2: RUNTIME (JRE only, smaller image and fewer vulnerabilities)
############################################
FROM eclipse-temurin:25-jre AS runtime

# Run as a normal user, NOT as root (OWASP: least privilege)
RUN groupadd --system --gid 1001 app \
 && useradd  --system --uid 1001 --gid app --home-dir /app app

WORKDIR /app

# Upload directory (avatars, logos) and config directory. Give ownership to the app user.
RUN mkdir -p /app/uploads /app/config && chown -R app:app /app

# Copy in order from "rarely changes" to "changes often" to make use of the cache
COPY --from=build --chown=app:app /workspace/extracted/dependencies/ ./
COPY --from=build --chown=app:app /workspace/extracted/spring-boot-loader/ ./
COPY --from=build --chown=app:app /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=app:app /workspace/extracted/application/ ./

USER app

# Application port (server.port in application.yml)
EXPOSE 8686

# Limit the heap by the container RAM instead of the host RAM
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    TZ=Asia/Ho_Chi_Minh

# Spring reads /app/config/application.yml automatically (the ./config folder next to the working directory).
# exec lets java receive SIGTERM, so the app shuts down gracefully on docker stop.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/hr-management-0.0.1-SNAPSHOT.jar"]
