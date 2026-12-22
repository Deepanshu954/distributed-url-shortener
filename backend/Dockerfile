# Multi-stage: build with Maven, run on JRE only
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -q package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=build --chown=appuser:appgroup /workspace/target/url-shortener-*.jar app.jar
USER appuser
EXPOSE 8080
HEALTHCHECK --start-period=60s --start-interval=2s --interval=10s --timeout=3s --retries=5 CMD wget -qO- http://localhost:8080/actuator/health/readiness || exit 1
# Override per environment (render.yaml uses a smaller heap). G1, not ZGC: with a heap this small ZGC needs well over 768 MB in total and gets killed.
ENV JAVA_OPTS="-XX:+UseG1GC -Xms256m -Xmx512m -XX:MaxMetaspaceSize=192m"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
