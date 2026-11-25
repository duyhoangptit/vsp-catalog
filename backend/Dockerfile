# syntax=docker/dockerfile:1.7
# VinSpeed standard (devops/standards/README.md). Build context = backend/ (holds pom.xml):
#   docker build -t vsp-catalog-service backend/
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline || true
COPY src/ src/
# Tests/format run in CI; the image build only packages.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q package -DskipTests -DskipITs -Djacoco.skip=true -Dspotless.check.skip=true \
 && java -Djarmode=tools -jar target/catalog.jar extract --layers --launcher --destination /extracted

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S catalog && adduser -S -G catalog -h /app catalog
WORKDIR /app
COPY --from=build /extracted/dependencies/ ./
COPY --from=build /extracted/spring-boot-loader/ ./
COPY --from=build /extracted/snapshot-dependencies/ ./
COPY --from=build /extracted/application/ ./
USER catalog
EXPOSE 8085
# container: logback-spring.xml logs JSON to stdout (Alloy -> Loki)
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    SPRING_PROFILES_INCLUDE=container
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8085/actuator/health/readiness >/dev/null || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
