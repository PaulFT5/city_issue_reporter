# syntax=docker/dockerfile:1
# Shared multi-stage build for every Spring Boot module.
# Usage (from compose): build arg MODULE = report-service | dashboard-service | mcp-server | agent

FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -B -pl ${MODULE} -am package -DskipTests

FROM eclipse-temurin:21-jre
ARG MODULE
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
COPY --from=build /src/${MODULE}/target/app.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
