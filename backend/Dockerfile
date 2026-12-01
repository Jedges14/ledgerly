# syntax=docker/dockerfile:1
# Multi-stage build: compile with the JDK, run on the smaller JRE as a non-root user.

FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /app
# Dependencies first so they are cached until pom.xml changes.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q -DskipTests package && cp target/ledgerly-*.jar app.jar

FROM eclipse-temurin:21.0.13.1_2-jre-noble
RUN useradd --system --uid 10001 ledgerly \
    && mkdir -p /data/receipts && chown ledgerly /data/receipts
WORKDIR /app
COPY --from=build /app/app.jar app.jar
USER ledgerly
# Receipt files go to a volume path; hosts can override any of these.
ENV RECEIPT_STORAGE_DIR=/data/receipts
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
