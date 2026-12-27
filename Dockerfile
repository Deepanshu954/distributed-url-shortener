# Two images from one file:
#   docker build --target api .   the server alone; Docker Compose runs two of them behind nginx
#   docker build .                the server with the web app inside, so one address has everything (the live demo)

FROM maven:3.9-eclipse-temurin-21 AS server-build
WORKDIR /workspace
COPY backend/pom.xml backend/maven-mirror.xml ./
# A step of its own: it is only repeated when the dependencies change.
RUN mvn -q -B -s maven-mirror.xml dependency:go-offline
COPY backend/src ./src
RUN mvn -q -B -s maven-mirror.xml package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS api
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=server-build --chown=appuser:appgroup /workspace/target/url-shortener-*.jar app.jar
USER appuser
EXPOSE 8080
HEALTHCHECK --start-period=60s --interval=10s --timeout=3s --retries=5 CMD wget -qO- http://localhost:8080/actuator/health/readiness || exit 1
# Override per environment (render.yaml uses a smaller heap). G1, not ZGC: with a heap this small ZGC needs well over 768 MB in total and gets killed.
ENV JAVA_OPTS="-XX:+UseG1GC -Xms256m -Xmx512m -XX:MaxMetaspaceSize=192m"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]

FROM node:22-alpine AS web-build
WORKDIR /workspace
COPY frontend/package*.json ./
RUN npm ci
COPY frontend ./
RUN npm run build

FROM api
COPY --from=web-build /workspace/dist /app/web
ENV APP_WEB_DIR=/app/web
