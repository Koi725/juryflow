# ---- build stage ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests -DskipITs

# ---- runtime stage: JRE on Alpine, non-root ----
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 1001 juryflow && adduser -S -u 1001 -G juryflow -H -s /sbin/nologin juryflow
WORKDIR /app
COPY --from=build /build/target/juryflow-server.jar app.jar
USER juryflow

# JVM flags come from the environment (override JAVA_OPTS in compose). Heap follows the container memory limit.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/api/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
